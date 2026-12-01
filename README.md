# techo-maintenance

Servicio de solicitudes de mantenimiento de Techo, una plataforma de arriendos para estudiantes (proyecto académico con datos falsos). Registra cada solicitud sobre un contrato activo, la lleva por su ciclo de vida, guarda fotos del reporte y de la evidencia en S3 y avisa los hitos con eventos. Java 21 y Spring Boot 3.5.16, en el puerto 8203.

El contrato HTTP está en [openapi/openapi.yaml](openapi/openapi.yaml) y los patrones, en [PATRONES.md](PATRONES.md).

## Ciclo de la solicitud

| Estado | Acciones permitidas | Pasa a |
| --- | --- | --- |
| `OPEN` | asignar, cancelar | `ASSIGNED`, `CANCELLED` |
| `ASSIGNED` | reasignar, iniciar, cancelar | `ASSIGNED`, `IN_PROGRESS`, `CANCELLED` |
| `IN_PROGRESS` | cerrar con al menos una evidencia confirmada | `CLOSED` |
| `CLOSED`, `CANCELLED` | ninguna | |

Una transición no permitida responde 409 (`INVALID_TRANSITION`). Cerrar sin evidencia confirmada responde 422 (`EVIDENCE_REQUIRED`). Se emiten `maintenance.created`, `maintenance.assigned` (también al reasignar) y `maintenance.closed`, con `source` igual a `maintenance`.

## Cómo se corre

Necesita un Postgres con el esquema `maintenance` ya migrado por `techo-db` (este servicio no crea ni migra tablas), el servicio `contracts`, una API S3 y una cola compatible con SQS o un tema SNS. En local todo eso lo levanta `techo-dev`.

Constrúyelo desde esta carpeta, indicando dónde está `techo-java-commons`:

```sh
docker build --build-context commons=../../libs/techo-java-commons -t techo/maintenance:dev .
```

Con el stack de `techo-dev` arriba y las migraciones aplicadas:

```sh
cp .env.example .env
docker run --rm --network techo_default --publish 127.0.0.1:8203:8203 --env-file .env techo/maintenance:dev
```

`GET /health` responde `{"status":"UP"}` y `GET /metrics` entrega las métricas en formato Prometheus, con el estado del circuito hacia `contracts`, los reintentos y los contadores `outbox_published_total` y `outbox_failed_total`. La salud solo dice que el proceso responde: no consulta la base ni las demás dependencias, y el servicio arranca aunque no estén. No se exponen las rutas `/actuator`. Una ruta desconocida, incluida `/error`, responde 404 en `application/problem+json`.

## Registros

La consola escribe una línea JSON por evento (formato `logstash` de Spring Boot). Cada petición, salvo `/health` y `/metrics`, deja una línea con `requestId`, `method`, `route`, `status` y `durationMs`, además de `traceId`. `route` es la plantilla, como `/requests/{id}`, o `unmatched` si la ruta no existe. Esa línea no lleva identificadores de la ruta, parámetros, cuerpos, cabeceras ni usuarios. Para seguir una petición en Loki, filtra por su `requestId`.

## Variables

| Variable | Para qué | Si falta |
| --- | --- | --- |
| `PORT` | puerto HTTP | 8203 |
| `APP_ENV` | ambiente; el servicio no cambia su comportamiento con ella | |
| `DB_HOST`, `DB_USER`, `DB_PASSWORD` | Postgres | obligatorias |
| `DB_PORT`, `DB_NAME`, `DB_SCHEMA` | Postgres | `5432`, `techo`, `maintenance` |
| `CONTRACTS_URL` | servicio de contratos | obligatoria |
| `S3_BUCKET` | bucket de archivos | obligatoria |
| `S3_ENDPOINT` | dirección interna de la API S3 | la de AWS |
| `S3_PUBLIC_ENDPOINT` | dirección que usa el navegador | `S3_ENDPOINT` |
| `S3_ACCESS_KEY`, `S3_SECRET_KEY` | credenciales de S3 | cadena de credenciales de AWS |
| `AWS_REGION` | región | `us-east-1` |
| `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY` | credenciales de SQS y SNS en local | cadena de credenciales de AWS |
| `EVENT_PUBLISHER` | `sqs-routes` o `sns` | obligatoria |
| `EVENT_ROUTES_FILE` | tabla de rutas con `sqs-routes` | la copia que trae la imagen |
| `QUEUE_NOTIFICATIONS_URL` | cola de notificaciones con `sqs-routes` | obligatoria con `sqs-routes` |
| `SQS_ENDPOINT` | API SQS local | la de AWS |
| `SNS_TOPIC_ARN` | tema con `sns` | obligatoria con `sns` |

Con `sqs-routes`, el arranque falla si alguno de los tres eventos no tiene ruta o si falta la URL de su cola. `eventos/rutas.json` es una copia de la tabla de rutas común del proyecto.

## Fotos

1. `POST /attachments/upload-url` deja el adjunto en `PENDING` y entrega una URL prefirmada válida 15 minutos.
2. Quien sube hace `PUT` a esa URL con el mismo `Content-Type`. Solo se aceptan `image/jpeg`, `image/png` e `image/webp`.
3. `POST /attachments/{id}/confirmation` exige `{requestId}` en el cuerpo (400 si falta) y `Remote-User` (401 si falta). Si el adjunto no es de esa solicitud o no lo creó ese usuario (`uploaded_by`), responde 404 sin cambiar nada, igual que si no existiera y aunque ya esté confirmado. Después comprueba que el objeto exista: si no, responde 422 (`UPLOAD_NOT_FOUND`).

Este servicio no sabe si quien llama puede ver la solicitud: `portal-api` lo comprueba antes de reenviar la confirmación.

Los objetos quedan en `maintenance/<solicitud>/<adjunto>.<extensión>`. El detalle de una solicitud solo muestra los confirmados. A una solicitud cerrada o cancelada no se le agregan ni confirman fotos.

Una URL prefirmada la puede usar quien la tenga, varias veces, hasta que venza, y una segunda carga reemplaza el objeto ([S3-PREFIRMADAS](https://docs.aws.amazon.com/AmazonS3/latest/userguide/using-presigned-url.html)). Por eso la foto se puede reemplazar durante esos 15 minutos, incluso ya confirmada.

La firma se calcula con la dirección de quien va a usar la URL: con `X-Client: bot` usa `S3_ENDPOINT`, porque el bot está en la red interna, y en los demás casos usa `S3_PUBLIC_ENDPOINT`. Esto aplica a las URL de carga y de descarga.

## Cómo se prueba

```sh
docker build --build-context commons=../../libs/techo-java-commons --target test .
```

No necesita base ni servicios: usa H2 en memoria en lugar de Postgres, servidores HTTP de prueba en lugar de `contracts`, S3 y SQS, y un doble para SNS. Una prueba compara las rutas de OpenAPI con las que atiende el servicio. La construcción falla si una prueba falla o si la cobertura de líneas o de ramas baja del 80 % (JaCoCo).

H2 no es Postgres: estas pruebas no comprueban el mapeo contra el esquema de `techo-db`. Para revisarlo, arranca la imagen contra una base migrada con `SPRING_JPA_HIBERNATE_DDL_AUTO=validate` y `SPRING_JPA_PROPERTIES_HIBERNATE_BOOT_ALLOW_JDBC_METADATA_ACCESS=true`: el arranque falla si falta una tabla o columna, o si un tipo no coincide.

## Reglas propias

Salvo donde se cita una fuente, cada fila es Decisión propia del proyecto.

| Tema | Decisión |
| --- | --- |
| Quién actúa | Crear, asignar, iniciar, cerrar, cancelar, pedir una URL de carga y confirmarla exigen `Remote-User` (401 si falta). El servicio no decide por rol |
| Canal | Crear exige `X-Client` con `web`, `admin` o `bot`; si falta o es `job`, responde 400 |
| Contrato | Si no existe, no es del inquilino o no está activo, responde 422 con `LEASE_NOT_FOUND`, `LEASE_TENANT_MISMATCH` o `LEASE_NOT_ACTIVE` |
| `contracts` caído | 503 `UPSTREAM_ERROR`; una respuesta inesperada, 502. Hay 3 intentos con espera exponencial aleatoria solo ante errores de red, tiempos agotados, 429 y 5xx. El circuito mira los últimos 10 intentos (mínimo 6), se abre con 50 % de fallos y espera 10 s |
| Textos | `description` y `closingNotes` admiten de 1 a 2000 caracteres; `fileName`, de 1 a 255 y no se guarda |
| Confirmación | Repetirla devuelve el mismo adjunto |
| Lista | De la solicitud más nueva a la más antigua |
| Cambios simultáneos | La columna `version` da bloqueo optimista; quien pierde recibe 409 |
| Relevo | Cada 2 s publica de a un evento por transacción, hasta 20 por vuelta, con `for update skip locked`. Al primer fallo se detiene; el evento fallido queda pendiente, con `attempts` y `last_error`, y pasa detrás de los que tienen menos intentos |

No hay límite de tamaño ni revisión del contenido de las fotos: la URL prefirmada solo fija la llave y el `Content-Type`.

## Maven wrapper e integración continua

El wrapper es la distribución de solo script (`only-script`) de la versión 3.3.4, con Maven 3.9.16 y la suma SHA-256 de su distribución, igual que en `techo-java-commons`. Se genera en un contenedor:

```sh
docker build --target wrapper --output type=local,dest=. .
```

Para usar `./mvnw` fuera de Docker necesitas JDK 21 y la librería común instalada en tu repositorio Maven local.

`.github/workflows/ci.yml` llama a `java.yml` de `techo-ci` con el contexto `commons`. Como ese repo es privado, necesita el secreto `CONTEXTS_TOKEN`.

## Licencia

Techo es un proyecto académico. El código y el contenido propio de este repo se publican bajo la [GNU General Public License, versión 2](LICENSE), sin versiones posteriores (SPDX `GPL-2.0-only`).

Quedan excluidos `mvnw`, `mvnw.cmd` y `.mvn/wrapper/maven-wrapper.properties`: son del Maven Wrapper de la Apache Software Foundation y se rigen por la Apache License 2.0. Los dos scripts se conservan sin cambios, con su cabecera. A esos tres archivos se aplican:

- [licenses/Apache-2.0.txt](licenses/Apache-2.0.txt): el texto completo de la licencia.
- [licenses/Maven-Wrapper-NOTICE.txt](licenses/Maven-Wrapper-NOTICE.txt): el archivo `NOTICE` del Maven Wrapper 3.3.4.

## Aviso académico

Proyecto académico, no es un canal oficial de la Universidad Distrital. Los datos de ejemplo son falsos.
