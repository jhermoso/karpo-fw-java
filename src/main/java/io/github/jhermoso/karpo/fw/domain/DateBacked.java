package io.github.jhermoso.karpo.fw.domain;

import java.time.LocalDate;

/**
 * Lo implementan los objetos de valor de fecha civil: un día de calendario sin hora ni zona
 * horaria. Los adaptadores de persistencia los enlazan como fechas, nunca como instantes, para que
 * el día no pueda moverse con la zona horaria de la sesión o del servidor.
 */
public interface DateBacked {

    /** El día de calendario subyacente. */
    LocalDate baseDate();
}
