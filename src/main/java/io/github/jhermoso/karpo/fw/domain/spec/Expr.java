package io.github.jhermoso.karpo.fw.domain.spec;

/**
 * Nodo del árbol de expresiones de una especificación. Es dato, no código: cada adaptador de
 * persistencia lo traduce a su lenguaje de consulta (dialectos SQL, filtros de documentos...).
 *
 * <p>El conjunto de nodos es cerrado. Las reglas de negocio que no se pueden expresar con los nodos
 * estándar son nodos {@link CustomExpr}, que cada adaptador implementa explícitamente.
 */
public sealed interface Expr permits Compare, AndExpr, OrExpr, NotExpr, Const, AnyExpr, CustomExpr {
}
