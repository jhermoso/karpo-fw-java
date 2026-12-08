package io.github.jhermoso.karpo.fw.application.approval;

import io.github.jhermoso.karpo.fw.application.authz.Permission;
import io.github.jhermoso.karpo.fw.domain.approval.Action;
import io.github.jhermoso.karpo.fw.domain.approval.Request;
import io.github.jhermoso.karpo.fw.domain.spec.Field;
import io.github.jhermoso.karpo.fw.domain.spec.Fields;
import io.github.jhermoso.karpo.fw.internal.GoText;

/** Funciones de las aprobaciones. */
public final class Approvals {

    /** La clave de unicidad de las pendientes como campo de especificación (columna {@code pending_key}). */
    public static final Field<Request, String> PENDING_KEY_FIELD = Fields.comparable("pending_key", Request::pendingKey);

    private Approvals() {
    }

    /**
     * El permiso de aprobar (o rechazar) una acción: {@code purchases.supplier.block} da
     * {@code Purchases.Supplier.ApproveBlock}. Una acción mal formada da {@code ..Approve}, como en
     * Go: no está bien formado y nunca se concede.
     */
    public static Permission approvePermission(Action action) {
        Action.Segments s = action.segments().orElse(new Action.Segments("", "", ""));
        return Permission.of(pascal(s.context()), pascal(s.resource()), "Approve" + pascal(s.verb()));
    }

    static String pascal(String s) {
        StringBuilder b = new StringBuilder();
        for (String p : s.split("_", -1)) {
            if (!p.isEmpty()) {
                int first = p.codePointAt(0);
                int n = Character.charCount(first);
                b.append(GoText.toUpper(p.substring(0, n))).append(p.substring(n));
            }
        }
        return b.toString();
    }
}
