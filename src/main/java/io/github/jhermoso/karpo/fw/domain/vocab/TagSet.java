package io.github.jhermoso.karpo.fw.domain.vocab;

import io.github.jhermoso.karpo.fw.internal.GoText;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Un conjunto inmutable y ordenado de etiquetas distintas. Puede estar vacío. */
public final class TagSet {

    /** El conjunto vacío. */
    public static final TagSet EMPTY = new TagSet(List.of());

    private final List<Tag> tags;

    private TagSet(List<Tag> tags) {
        this.tags = tags;
    }

    /**
     * Construye un conjunto a partir de etiquetas en bruto. Si alguna no es válida, lanza el error
     * de la primera.
     */
    public static TagSet of(String... labels) {
        List<Tag> tags = new ArrayList<>(labels.length);
        for (String label : labels) {
            tags.add(Tag.of(label));
        }
        return ofTags(tags);
    }

    /** Construye un conjunto a partir de etiquetas válidas. */
    public static TagSet ofTags(Collection<Tag> tags) {
        List<Tag> sorted = new ArrayList<>(tags);
        sorted.sort((a, b) -> GoText.compareCodePoints(a.value(), b.value()));
        List<Tag> distinct = new ArrayList<>(sorted.size());
        for (Tag tag : sorted) {
            if (distinct.isEmpty() || !distinct.getLast().equals(tag)) {
                distinct.add(tag);
            }
        }
        return new TagSet(List.copyOf(distinct));
    }

    /** Las etiquetas, en orden. */
    public List<Tag> tags() {
        return tags;
    }

    /** El número de etiquetas. */
    public int size() {
        return tags.size();
    }

    /** Dice si la etiqueta está en el conjunto. */
    public boolean contains(Tag tag) {
        return tags.contains(tag);
    }

    /** Un conjunto nuevo que incluye la etiqueta. */
    public TagSet with(Tag tag) {
        List<Tag> all = new ArrayList<>(tags);
        all.add(tag);
        return ofTags(all);
    }

    /** Un conjunto nuevo que excluye la etiqueta. */
    public TagSet without(Tag tag) {
        List<Tag> rest = new ArrayList<>(tags);
        rest.remove(tag);
        return new TagSet(List.copyOf(rest));
    }

    /** Dos conjuntos son iguales si contienen las mismas etiquetas. */
    @Override
    public boolean equals(Object o) {
        return o instanceof TagSet other && tags.equals(other.tags);
    }

    @Override
    public int hashCode() {
        return tags.hashCode();
    }

    /** Devuelve "a, b, c". */
    @Override
    public String toString() {
        List<String> parts = new ArrayList<>(tags.size());
        for (Tag tag : tags) {
            parts.add(tag.value());
        }
        return String.join(", ", parts);
    }
}
