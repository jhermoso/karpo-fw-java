package io.github.jhermoso.karpo.fw.domain;

/**
 * Lo que debe cumplir toda identidad de entidad. Las identidades son objetos de valor fuertemente
 * tipados, así que nunca se puede pasar un {@code PartyId} donde se espera un {@code OrderId}. La
 * forma de declarar una es heredar de una clase base:
 *
 * <pre>{@code
 * public final class PartyId extends UuidIdentifier {
 *     public PartyId(UUID value) { super(value); }
 * }
 * }</pre>
 *
 * <p>{@code equals} y {@code hashCode} son por valor, y {@link #toString()} devuelve el texto
 * canónico del identificador.
 */
public interface Identifier {

    /** Dice si el identificador es el valor cero (sin asignar). */
    boolean isZero();

    /** El texto canónico del identificador. */
    @Override
    String toString();
}
