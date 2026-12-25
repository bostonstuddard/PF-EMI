package dev.emi.emi.recipe;

import java.util.Arrays;

/** Matching for unit-cost vanilla crafting slots. Each slot must hold one component variant. */
final class SlotAllocation {
    private SlotAllocation() {}

    // Edges are 0 for no match, 1 for exact and 2 for a vanilla-accepted subtype.
    static int[] assign(byte[][] edges, int[] capacity) {
        int[] result = new int[edges.length];
        Arrays.fill(result, -1);
        int[] remaining = capacity.clone();
        for (int slot = 0; slot < result.length; slot++) {
            if (edges[slot] != null) {
                place(slot, edges, remaining, result, new boolean[capacity.length]);
            }
        }
        return result;
    }

    private static boolean place(int slot, byte[][] edges, int[] remaining, int[] result, boolean[] visited) {
        for (int rank = 1; rank <= 2; rank++) {
            for (int source = 0; source < remaining.length; source++) {
                if (visited[source] || edges[slot][source] != rank) continue;
                visited[source] = true;
                if (remaining[source] > 0) {
                    remaining[source]--;
                    result[slot] = source;
                    return true;
                }
                // A flexible earlier ingredient may be able to use a different stack.
                for (int other = 0; other < result.length; other++) {
                    if (result[other] == source && place(other, edges, remaining, result, visited)) {
                        result[slot] = source;
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
