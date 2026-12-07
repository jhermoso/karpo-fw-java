package io.github.jhermoso.karpo.fw.domain;

/** Lo implementan los identificadores que se almacenan como entero de 64 bits. */
public interface LongBacked {

    /** El entero subyacente. */
    long baseLong();
}
