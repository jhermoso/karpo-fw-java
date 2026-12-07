package io.github.jhermoso.karpo.fw.domain.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.jhermoso.karpo.fw.domain.UUID;
import io.github.jhermoso.karpo.fw.domain.vocab.Actor;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AuditedTest {

    private static final Actor ANA = Actor.of(UUID.generate(), "Ana");
    private static final Actor LUIS = Actor.of(UUID.generate(), "Luis");
    private static final Instant T0 = OffsetDateTime.parse("2025-03-01T10:00:00+01:00").toInstant();

    @Test
    void auditStamp() {
        Contract c = Samples.contract();

        Auditable.stamp(c, ANA, T0);
        assertEquals(Optional.of(new AuditStamp(T0, ANA, Optional.empty(), Optional.empty())), c.auditStamp(),
                "first stamp is the creation");
        assertEquals(Optional.of(ANA), c.audited.createdBy());
        assertEquals(Optional.of(Instant.parse("2025-03-01T09:00:00Z")), c.audited.createdAt());
        assertEquals(Optional.empty(), c.audited.modifiedAt());
        assertEquals(Optional.empty(), c.audited.modifiedBy());

        Instant later = T0.plus(Duration.ofHours(1));
        Auditable.stamp(c, LUIS, later);
        assertEquals(Optional.of(ANA), c.audited.createdBy(), "later stamps are modifications");
        assertEquals(Optional.of(T0), c.audited.createdAt());
        assertEquals(Optional.of(LUIS), c.audited.modifiedBy());
        assertEquals(Optional.of(later), c.audited.modifiedAt());

        Audited restored = Audited.restored(c.auditStamp().orElseThrow());
        assertEquals(c.auditStamp(), restored.auditStamp(), "restore");
        assertEquals(Optional.of(LUIS), restored.modifiedBy());
    }

    @Test
    void anUnstampedAggregateHasNoAuditData() {
        Audited audited = new Audited();
        assertEquals(Optional.empty(), audited.auditStamp());
        assertEquals(Optional.empty(), audited.createdAt());
        assertEquals(Optional.empty(), audited.createdBy());
        assertEquals(Optional.empty(), audited.modifiedAt());
        assertEquals(Optional.empty(), audited.modifiedBy());
        assertEquals(Optional.empty(), Samples.contract().auditStamp());
    }

    @Test
    void aThirdStampReplacesTheModificationOnly() {
        Contract c = Samples.contract();
        Auditable.stamp(c, ANA, T0);
        Auditable.stamp(c, LUIS, T0.plusSeconds(1));
        Auditable.stamp(c, ANA, T0.plusSeconds(2));
        assertEquals(
                Optional.of(new AuditStamp(T0, ANA, Optional.of(T0.plusSeconds(2)), Optional.of(ANA))),
                c.auditStamp());
    }

    @Test
    void rejectsNulls() {
        Contract c = Samples.contract();
        assertThrows(NullPointerException.class, () -> Auditable.stamp(c, null, T0));
        assertThrows(NullPointerException.class, () -> Auditable.stamp(c, ANA, null));
        assertEquals(Optional.empty(), c.auditStamp());
        assertThrows(NullPointerException.class, () -> Audited.restored(null));
        Optional<Instant> noInstant = Optional.empty();
        Optional<Actor> noActor = Optional.empty();
        assertThrows(NullPointerException.class, () -> new AuditStamp(null, ANA, noInstant, noActor));
        assertThrows(NullPointerException.class, () -> new AuditStamp(T0, null, noInstant, noActor));
        assertThrows(NullPointerException.class, () -> new AuditStamp(T0, ANA, null, noActor));
        assertThrows(NullPointerException.class, () -> new AuditStamp(T0, ANA, noInstant, null));
    }
}
