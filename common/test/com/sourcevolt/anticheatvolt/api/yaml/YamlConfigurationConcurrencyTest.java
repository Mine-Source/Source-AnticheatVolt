package com.sourcevolt.anticheatvolt.api.yaml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class YamlConfigurationConcurrencyTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void concurrentIndependentYamlReadsAndWritesDoNotShareParserState() throws Exception {
        int workerCount = 8;
        int iterations = 40;
        ExecutorService executor = Executors.newFixedThreadPool(workerCount);
        try {
            List<Callable<Void>> workers = new ArrayList<>();
            for (int worker = 0; worker < workerCount; worker++) {
                final int workerId = worker;
                workers.add(() -> {
                    java.io.File file = temporaryDirectory.resolve("worker-" + workerId + ".yml").toFile();
                    for (int iteration = 0; iteration < iterations; iteration++) {
                        Configuration configuration = new Configuration();
                        configuration.set("worker", workerId);
                        configuration.set("iteration", iteration);
                        configuration.set("payload.message", "parallel-yaml-" + workerId + "-" + iteration);
                        YamlConfiguration.save(configuration, file);

                        Configuration loaded = YamlConfiguration.load(file);
                        assertNotNull(loaded, "YAML load returned null for worker " + workerId);
                        assertEquals(workerId, loaded.getInt("worker"));
                        assertEquals(iteration, loaded.getInt("iteration"));
                        assertEquals("parallel-yaml-" + workerId + "-" + iteration,
                                loaded.getString("payload.message"));
                    }
                    return null;
                });
            }

            List<Future<Void>> futures = executor.invokeAll(workers);
            for (Future<Void> future : futures) {
                future.get();
            }
        } finally {
            executor.shutdownNow();
        }
    }
}
