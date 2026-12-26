package dev.bladecraft.combat;

import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DeterministicTrajectoryTest {
    @Test void recordedMouseTrajectoryReplaysDeterministically() throws IOException {
        var stream = getClass().getResourceAsStream("/trajectories/basic_sweep.csv");
        assertNotNull(stream);
        List<Vec3[]> input;
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            input = reader.lines().filter(line -> !line.isBlank() && !line.startsWith("#"))
                    .map(line -> {
                        String[] values = line.split(",");
                        assertEquals(6, values.length);
                        return new Vec3[]{
                                new Vec3(Double.parseDouble(values[0]), Double.parseDouble(values[1]), Double.parseDouble(values[2])),
                                new Vec3(Double.parseDouble(values[3]), Double.parseDouble(values[4]), Double.parseDouble(values[5]))};
                    }).toList();
        }
        List<Vec3[]> first = replay(input);
        List<Vec3[]> second = replay(input);
        assertEquals(input.size(), first.size());
        assertNotEquals(first.get(0)[0], first.get(first.size() - 1)[0]);
        for (int i = 0; i < first.size(); i++) {
            assertEquals(first.get(i)[0], second.get(i)[0]);
            assertEquals(first.get(i)[1], second.get(i)[1]);
            assertTrue(first.get(i)[0].length() <= 1.55);
        }
    }

    private static List<Vec3[]> replay(List<Vec3[]> input) {
        SwordDynamics dynamics = new SwordDynamics();
        dynamics.setControlled(true);
        List<Vec3[]> output = new ArrayList<>();
        for (Vec3[] pose : input) {
            dynamics.step(pose[0], pose[1], .05);
            output.add(new Vec3[]{dynamics.position(), dynamics.rotation()});
        }
        return output;
    }
}
