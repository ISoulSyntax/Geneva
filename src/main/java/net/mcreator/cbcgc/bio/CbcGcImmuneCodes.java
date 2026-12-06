package net.mcreator.cbcgc.bio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

/** Rules for unordered, non-repeating immune and compatibility pairs. */
public final class CbcGcImmuneCodes {
    public static final int PAIR_COUNT = 25;
    public static final int BASE_SIZE = 5;

    public static List<Integer> generate(Random random, int size) {
        if (size < 1 || size > PAIR_COUNT) throw new IllegalArgumentException("Invalid code size");
        var pairs = new ArrayList<Integer>();
        for (int i = 0; i < PAIR_COUNT; i++) pairs.add(i);
        Collections.shuffle(pairs, random);
        return List.copyOf(pairs.subList(0, size));
    }

    public static boolean valid(List<Integer> code, int min, int max) {
        return code != null && code.size() >= min && code.size() <= max
                && code.stream().allMatch(pair -> pair != null && pair >= 0 && pair < PAIR_COUNT)
                && new HashSet<>(code).size() == code.size();
    }

    public static int protectionPercent(List<Integer> immune, List<Integer> strain) {
        if (!valid(immune, BASE_SIZE, 7) || !valid(strain, 1, BASE_SIZE))
            throw new IllegalArgumentException("Invalid immune code");
        int matches = 0;
        for (int pair : strain) if (immune.contains(pair)) matches++;
        return matches * 100 / strain.size();
    }

    public static String pairName(int pair) {
        if (pair < 0 || pair >= PAIR_COUNT) throw new IllegalArgumentException("Invalid pair");
        return "" + (char) ('a' + pair / 5) + (char) ('1' + pair % 5);
    }

    private CbcGcImmuneCodes() { }
}
