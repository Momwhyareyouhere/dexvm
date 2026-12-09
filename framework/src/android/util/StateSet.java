package android.util;

/** Helpers for view state sets: lists of state attribute IDs, negative meaning "not set". */
public class StateSet {
    public static final int[] WILD_CARD = new int[0];
    public static final int[] NOTHING = new int[] {0};

    public static boolean isWildCard(int[] stateSetOrSpec) { return stateSetOrSpec.length == 0 || stateSetOrSpec[0] == 0; }

    /** Whether all of spec's states hold in stateSet. */
    public static boolean stateSetMatches(int[] spec, int[] stateSet) {
        if (stateSet == null) return spec == null || isWildCard(spec);
        for (int s : spec) {
            if (s == 0) return true;
            boolean want = s > 0, has = false;
            int id = want ? s : -s;
            for (int x : stateSet) {
                if (x == 0) break;
                if (x == id) { has = true; break; }
            }
            if (has != want) return false;
        }
        return true;
    }

    public static boolean stateSetMatches(int[] spec, int state) {
        for (int s : spec) {
            if (s == 0) return true;
            if (s > 0 ? s != state : -s == state) return false;
        }
        return true;
    }

    public static int[] trimStateSet(int[] states, int newSize) {
        if (states.length == newSize) return states;
        int[] r = new int[newSize];
        System.arraycopy(states, 0, r, 0, newSize);
        return r;
    }
}
