package io.github.jhermoso.karpo.fw.application;

import io.github.jhermoso.karpo.fw.domain.Context;
import java.util.List;

/** Las parties que se fusionaron en otra: sus ids, como texto de UUID. */
@FunctionalInterface
public interface MergedParties {

    List<String> mergedParties(Context ctx);
}
