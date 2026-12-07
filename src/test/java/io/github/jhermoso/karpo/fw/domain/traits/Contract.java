package io.github.jhermoso.karpo.fw.domain.traits;

import io.github.jhermoso.karpo.fw.domain.vocab.Money;
import io.github.jhermoso.karpo.fw.domain.vocab.RegulationSource;
import io.github.jhermoso.karpo.fw.domain.vocab.TagSet;
import io.github.jhermoso.karpo.fw.domain.vocab.ValidPeriod;
import java.util.Map;

/**
 * Un agregado compuesto con rasgos en lugar de con una clase base: guarda los componentes y delega
 * en ellos. Implementa Regulated y Temporal a la vez con un solo validPeriod().
 */
final class Contract implements Activatable, Temporal, Regulated, Auditable, TestMarked, Snapshotter {

    final Activation activation = new Activation();
    final Validity validity;
    final Audited audited = new Audited();
    final TestFlag testFlag = new TestFlag();
    private final RegulationSource source;
    Money amount = Money.of("0", "EUR");
    TagSet tags = TagSet.EMPTY;

    Contract(ValidPeriod period, RegulationSource source) {
        this.validity = new Validity(period);
        this.source = source;
    }

    @Override
    public boolean isActive() {
        return activation.isActive();
    }

    @Override
    public ValidPeriod validPeriod() {
        return validity.validPeriod();
    }

    @Override
    public RegulationSource regulationSource() {
        return source;
    }

    @Override
    public Audited audited() {
        return audited;
    }

    @Override
    public boolean isTest() {
        return testFlag.isTest();
    }

    @Override
    public Map<String, Object> auditSnapshot() {
        return Map.of("active", isActive(), "amount", amount, "tags", tags.toString());
    }
}
