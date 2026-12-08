package io.github.jhermoso.karpo.fw.testing;

import io.github.jhermoso.karpo.fw.domain.AggregateRoot;
import io.github.jhermoso.karpo.fw.domain.BaseAggregateRoot;
import io.github.jhermoso.karpo.fw.domain.Event;
import io.github.jhermoso.karpo.fw.domain.EventMeta;
import io.github.jhermoso.karpo.fw.domain.RuleViolationException;
import io.github.jhermoso.karpo.fw.domain.Validation;
import io.github.jhermoso.karpo.fw.domain.spec.Field;
import io.github.jhermoso.karpo.fw.domain.spec.Fields;
import io.github.jhermoso.karpo.fw.domain.spec.OrderedField;
import io.github.jhermoso.karpo.fw.domain.spec.TextField;

/** El agregado de las pruebas de la capa de aplicación (el {@code repotest.Widget} de Go, sin lo que sólo usa la persistencia). */
public final class Widget extends BaseAggregateRoot<WidgetId> {

    public static final String KIND = "repotest.widget";

    public static final TextField<Widget> NAME = Fields.text("name", Widget::name);
    public static final OrderedField<Widget, Long> PRICE = Fields.ordered("price", Widget::price);
    public static final Field<Widget, Boolean> ACTIVE = Fields.comparable("active", Widget::active);

    public record Created(EventMeta meta, String name) implements Event {
        public static final String TYPE = "repotest.widget_created";

        @Override
        public String eventType() {
            return TYPE;
        }
    }

    public record Renamed(EventMeta meta, String from, String to) implements Event {
        public static final String TYPE = "repotest.widget_renamed";

        @Override
        public String eventType() {
            return TYPE;
        }
    }

    private String name;
    private long price;
    private final boolean active;

    private Widget(WidgetId id, String name, long price, boolean active) {
        super(KIND, id);
        this.name = name;
        this.price = price;
        this.active = active;
    }

    /** Un widget nuevo: levanta {@link Created}. */
    public static Widget create(WidgetId id, String name, long price, boolean active) {
        Widget w = reconstitute(id, name, price, active);
        w.raise(new Created(w.newEventMeta(), name));
        return w;
    }

    /** Un widget activo de precio 100. */
    public static Widget create(String name) {
        return create(WidgetId.generate(), name, 100, true);
    }

    public static Widget reconstitute(WidgetId id, String name, long price, boolean active) {
        Validation v = new Validation();
        v.require(!name.isEmpty(), "name", "required", "name is required");
        v.require(price >= 0, "price", "range", "price must not be negative");
        v.throwIfInvalid();
        return new Widget(id, name, price, active);
    }

    public String name() {
        return name;
    }

    public long price() {
        return price;
    }

    public boolean active() {
        return active;
    }

    public void rename(String to) {
        if (to.isEmpty()) {
            throw new RuleViolationException("widget.name_required", "name is required");
        }
        String from = name;
        name = to;
        raise(new Renamed(newEventMeta(), from, to));
    }

    public void setPrice(long price) {
        this.price = price;
    }

    /** Una copia con el mismo estado y la misma versión, sin eventos pendientes. */
    public Widget copy() {
        Widget c = new Widget(id(), name, price, active);
        AggregateRoot.markPersisted(c, version());
        return c;
    }
}
