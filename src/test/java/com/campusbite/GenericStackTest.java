package com.campusbite;

import com.campusbite.util.GenericStack;
import com.campusbite.util.Pair;
import com.campusbite.util.ServiceResponse;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests {@link GenericStack}, {@link Pair}, and {@link ServiceResponse}.
 */
class GenericStackTest {

    @Test
    void testLifoPushPopPeek() {
        GenericStack<String> stack = new GenericStack<>(3);
        assertTrue(stack.isEmpty());

        stack.push("Add Dosa");
        stack.push("Add Tea");
        assertEquals(2, stack.size());
        assertEquals("Add Tea", stack.peek());
        assertEquals("Add Tea", stack.pop());
        assertEquals("Add Dosa", stack.pop());
        assertTrue(stack.isEmpty());
    }

    @Test
    void testCapacityShiftWhenFull() {
        GenericStack<Integer> stack = new GenericStack<>(2);
        stack.push(1);
        stack.push(2);
        assertTrue(stack.isFull());

        stack.push(3); // Shifts out oldest (1)
        assertEquals(2, stack.size());
        assertEquals(3, stack.pop());
        assertEquals(2, stack.pop());
    }

    @Test
    void testEmptyPopThrows() {
        GenericStack<String> stack = new GenericStack<>(2);
        assertThrows(IllegalStateException.class, stack::pop);
    }

    @Test
    void testPairWithTwoTypeParametersAndServiceResponse() {
        Pair<String, Double> pair = new Pair<>("COMBO", 140.50);
        assertEquals("COMBO", pair.getFirst());
        assertEquals(140.50, pair.getSecond(), 0.001);

        ServiceResponse<Pair<String, Double>> resp = ServiceResponse.ok(pair, "Calculated");
        assertTrue(resp.isSuccess());
        assertEquals(pair, resp.getData());
    }
}
