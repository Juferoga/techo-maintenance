package co.techo.maintenance.web;

import co.techo.commons.error.FieldError;
import co.techo.commons.error.ValidationException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class Input {

    private static final Pattern UUID_TEXT = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
    private static final Pattern USER_ID = Pattern.compile("[\\x21-\\x2b\\x2d-\\x7e]{1,128}");

    private final List<FieldError> errors = new ArrayList<>();

    public static UUID pathId(String value) {
        Input input = new Input();
        UUID id = input.uuid("id", value);
        input.verify();
        return id;
    }

    public UUID uuid(String field, String value) {
        if (value == null || !UUID_TEXT.matcher(value).matches()) {
            reject(field, "Debe ser un UUID.");
            return null;
        }
        return UUID.fromString(value);
    }

    public String userId(String field, String value) {
        if (value == null || !USER_ID.matcher(value).matches()) {
            reject(field, "Debe ser un identificador de usuario válido.");
        }
        return value;
    }

    public String text(String field, String value, int maxLength) {
        String text = value == null ? "" : value.strip();
        if (text.isEmpty() || text.length() > maxLength || text.indexOf('\0') >= 0) {
            reject(field, "Escribe entre 1 y " + maxLength + " caracteres.");
        }
        return text;
    }

    public <E extends Enum<E>> E option(String field, String value, Class<E> type) {
        E[] options = type.getEnumConstants();
        return Arrays.stream(options)
                .filter(option -> option.name().equals(value))
                .findFirst()
                .orElseGet(() -> {
                    String accepted = Arrays.stream(options).map(Enum::name).collect(Collectors.joining(", "));
                    reject(field, "Usa uno de estos valores: " + accepted + ".");
                    return null;
                });
    }

    public void reject(String field, String message) {
        errors.add(new FieldError(field, message));
    }

    public void verify() {
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
    }
}
