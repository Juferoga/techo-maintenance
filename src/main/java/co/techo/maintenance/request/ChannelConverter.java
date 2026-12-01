package co.techo.maintenance.request;

import co.techo.commons.http.ClientKind;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter
public class ChannelConverter implements AttributeConverter<ClientKind, String> {

    @Override
    public String convertToDatabaseColumn(ClientKind channel) {
        return channel.value();
    }

    @Override
    public ClientKind convertToEntityAttribute(String column) {
        return ClientKind.parse(column)
                .orElseThrow(() -> new IllegalStateException("Canal desconocido: " + column));
    }
}
