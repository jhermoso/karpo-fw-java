package io.github.jhermoso.karpo.fw.events;

import io.github.jhermoso.karpo.fw.domain.Event;
import io.github.jhermoso.karpo.fw.domain.EventMeta;

/** Los eventos de las pruebas de este paquete y de los despachadores. */
public final class TestEvents {

    private TestEvents() {
    }

    public record PartyCreated(EventMeta meta, String name) implements Event {
        public static final String TYPE = "party.created";

        @Override
        public String eventType() {
            return TYPE;
        }
    }

    public record OrderPlaced(EventMeta meta) implements Event {
        public static final String TYPE = "order.placed";

        @Override
        public String eventType() {
            return TYPE;
        }
    }

    /** Un evento que no se puede escribir como JSON: lleva un hilo. */
    public record Shapeless(EventMeta meta, Thread worker) implements Event {
        @Override
        public String eventType() {
            return "test.shapeless";
        }
    }
}
