package io.github.jhermoso.karpo.fw.application.approval;

import io.github.jhermoso.karpo.fw.domain.Context;
import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.approval.Action;
import java.util.Set;

/** Dice si una acción exige aprobación en una empresa. */
@FunctionalInterface
public interface Policy {

    boolean requires(Context ctx, UUID company, Action action);

    /** La política por defecto: ninguna acción exige aprobación. */
    static Policy never() {
        return (ctx, company, action) -> false;
    }

    /** Exige aprobación para las acciones dadas, en todas las empresas. */
    static Policy fixed(Set<Action> actions) {
        Set<Action> copy = Set.copyOf(actions);
        return (ctx, company, action) -> copy.contains(action);
    }
}
