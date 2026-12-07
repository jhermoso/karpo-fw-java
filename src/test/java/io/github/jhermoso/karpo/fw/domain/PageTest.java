package io.github.jhermoso.karpo.fw.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.jhermoso.karpo.fw.domain.Fixtures.Account;
import io.github.jhermoso.karpo.fw.domain.spec.Order;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class PageTest {

    @Test
    void page() {
        // Normalize() de Go es aquí el comportamiento del constructor.
        PageRequest<Account> req = new PageRequest<>(0, 5000, List.of());
        assertEquals(1, req.number());
        assertEquals(PageRequest.MAX_PAGE_SIZE, req.size());
        assertEquals(0, req.offset());

        // Un número de página cuyo desplazamiento no cabe no debe dar la vuelta a uno negativo.
        for (long number : new long[] {Long.MAX_VALUE, Long.MAX_VALUE / 20 + 2}) {
            assertEquals(Long.MAX_VALUE, new PageRequest<Account>(number, 20, List.of()).offset(), "page " + number);
        }
        assertEquals(40, new PageRequest<Account>(3, 20, List.of()).offset());

        Page<Integer> p = Page.of(List.of(1, 2), 45, 3, 20);
        assertEquals(3, p.totalPages());
        Page<String> s = p.map(i -> String.valueOf((char) ('a' + i)));
        assertEquals("c", s.items().get(1));
        assertEquals(45, s.total());
    }

    @Test
    void pageRequestNormalizesAtItsExactBorders() {
        assertEquals(1, PageRequest.of(1, 10).number());
        assertEquals(2, PageRequest.of(2, 10).number());
        assertEquals(1, PageRequest.of(-3, 10).number());
        assertEquals(PageRequest.DEFAULT_PAGE_SIZE, PageRequest.of(1, 0).size());
        assertEquals(PageRequest.DEFAULT_PAGE_SIZE, PageRequest.of(1, -1).size());
        assertEquals(1, PageRequest.of(1, 1).size());
        assertEquals(1000, PageRequest.of(1, 1000).size());
        assertEquals(1000, PageRequest.of(1, 1001).size());
        assertEquals(20, PageRequest.DEFAULT_PAGE_SIZE);
        assertEquals(1000, PageRequest.MAX_PAGE_SIZE);
        assertEquals(List.of(), PageRequest.of(1, 10).sort());
    }

    @Test
    void pageRequestOffsetAtTheOverflowBorder() {
        long lastThatFits = Long.MAX_VALUE / 20 + 1;
        assertEquals((lastThatFits - 1) * 20, PageRequest.of(lastThatFits, 20).offset());
        assertEquals(Long.MAX_VALUE, PageRequest.of(lastThatFits + 1, 20).offset());
        assertEquals(0, PageRequest.of(1, 20).offset());
        assertEquals(20, PageRequest.of(2, 20).offset());
    }

    @Test
    void pageRequestKeepsAnImmutableCopyOfItsSort() {
        List<Order<Account>> sort = new ArrayList<>(List.of(Order.of("name", false)));
        PageRequest<Account> req = PageRequest.of(2, 10, sort);
        sort.clear();
        assertEquals(1, req.sort().size());
        assertEquals("name", req.sort().get(0).field());
        assertEquals(2, req.number());
        assertEquals(10, req.size());
        assertThrows(NullPointerException.class, () -> PageRequest.<Account>of(1, 10, null));
    }

    @Test
    void pageOfComputesTotalPages() {
        assertEquals(0, Page.of(List.of(), 0, 1, 20).totalPages());
        assertEquals(1, Page.of(List.of(), 1, 1, 20).totalPages());
        assertEquals(1, Page.of(List.of(), 20, 1, 20).totalPages());
        assertEquals(2, Page.of(List.of(), 21, 1, 20).totalPages());
        // Un tamaño no positivo pasa a ser el de por defecto.
        Page<String> defaulted = Page.of(List.of("a"), 41, 2, 0);
        assertEquals(20, defaulted.size());
        assertEquals(3, defaulted.totalPages());
        assertEquals(20, Page.of(List.of(), 41, 1, -5).size());
        assertEquals(1, Page.of(List.of(), 41, 1, 1).size());
        assertEquals(2, defaulted.number());
        assertEquals(List.of("a"), defaulted.items());
    }

    @Test
    void pageMapKeepsThePagingData() {
        Page<Integer> p = Page.of(List.of(1, 2), 45, 3, 20);
        Page<String> s = p.map(i -> "n" + i);
        assertEquals(new Page<>(List.of("n1", "n2"), 45, 3, 20, 3), s);
    }

    @Test
    void pageKeepsAnImmutableCopyOfItsItems() {
        List<Integer> items = new ArrayList<>(List.of(1, 2));
        Page<Integer> p = Page.of(items, 2, 1, 20);
        items.clear();
        assertEquals(List.of(1, 2), p.items());
        assertThrows(UnsupportedOperationException.class, () -> p.items().add(3));
        assertThrows(NullPointerException.class, () -> Page.of(Arrays.asList(1, null), 2, 1, 20));
    }
}
