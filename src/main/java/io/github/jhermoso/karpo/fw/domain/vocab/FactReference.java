package io.github.jhermoso.karpo.fw.domain.vocab;

import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.Validation;
import io.github.jhermoso.karpo.fw.internal.GoText;

/**
 * Apunta a un hecho de negocio emitido por otro contexto delimitado (una factura, un albarán...):
 * la identidad del hecho más su código de tipo, que se normaliza a mayúsculas.
 */
public record FactReference(UUID factId, String typeCode) {

    /** La longitud máxima del código de tipo, en bytes de UTF-8. */
    public static final int MAX_TYPE_CODE = 50;

    public FactReference {
        String code = GoText.toUpper(GoText.trimSpace(typeCode));
        Validation v = new Validation();
        v.require(factId != null && !factId.isZero(), "factId", "required", "fact id is required");
        v.require(!code.isEmpty(), "factTypeCode", "required", "fact type code is required");
        v.require(GoText.utf8Length(code) <= MAX_TYPE_CODE, "factTypeCode", "length",
            "fact type code must have at most 50 characters");
        v.throwIfInvalid();
        typeCode = code;
    }

    /** Valida la referencia. */
    public static FactReference of(UUID factId, String typeCode) {
        return new FactReference(factId, typeCode);
    }

    /** Devuelve "TYPE:id". */
    @Override
    public String toString() {
        return typeCode + ":" + factId;
    }
}
