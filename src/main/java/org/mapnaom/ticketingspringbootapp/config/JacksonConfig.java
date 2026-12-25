package org.mapnaom.ticketingspringbootapp.config;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.cfg.CoercionAction;
import tools.jackson.databind.cfg.CoercionInputShape;
import tools.jackson.databind.type.LogicalType;

@Configuration
class JacksonConfig {
    @Bean
    JsonMapperBuilderCustomizer strictRequestTypes() {
        return builder -> {
            builder.enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES);
            builder.disable(tools.jackson.databind.MapperFeature.ALLOW_COERCION_OF_SCALARS);
            builder.disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT);
            builder.withCoercionConfig(LogicalType.Textual, c -> {
                c.setCoercion(CoercionInputShape.Integer, CoercionAction.Fail);
                c.setCoercion(CoercionInputShape.Float, CoercionAction.Fail);
                c.setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail);
            });
            for (var type : new LogicalType[]{LogicalType.Integer, LogicalType.Boolean, LogicalType.Enum}) {
                builder.withCoercionConfig(type, c -> {
                    c.setCoercion(CoercionInputShape.EmptyString, CoercionAction.Fail);
                    if (type != LogicalType.Enum) c.setCoercion(CoercionInputShape.String, CoercionAction.Fail);
                    if (type != LogicalType.Integer) c.setCoercion(CoercionInputShape.Integer, CoercionAction.Fail);
                });
            }
        };
    }
}
