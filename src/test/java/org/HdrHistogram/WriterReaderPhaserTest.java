package org.HdrHistogram;

import org.junit.jupiter.api.Test;

import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class WriterReaderPhaserTest {
    @Test
    public void interruptedReaderStillWaitsForWriterAndRetainsInterrupt() throws Exception {
        WriterReaderPhaser phaser = new WriterReaderPhaser();
        long writer = phaser.writerCriticalSectionEnter();
        FutureTask<Boolean> flip = new FutureTask<>(() -> {
            phaser.readerLock();
            try {
                Thread.currentThread().interrupt();
                phaser.flipPhase(TimeUnit.MILLISECONDS.toNanos(5));
                return Thread.currentThread().isInterrupted();
            } finally {
                phaser.readerUnlock();
            }
        });
        Thread reader = new Thread(flip);
        try {
            reader.start();
            // The first sleep consumes the interrupt. Hold the writer until the reader sleeps again.
            long start = System.nanoTime();
            while (reader.getState() != Thread.State.TIMED_WAITING && !flip.isDone()) {
                assertTrue(System.nanoTime() - start < TimeUnit.SECONDS.toNanos(5), "reader did not sleep");
                Thread.yield();
            }
            assertFalse(flip.isDone(), "reader returned before the writer left");
        } finally {
            phaser.writerCriticalSectionExit(writer);
        }
        assertTrue(flip.get(5, TimeUnit.SECONDS), "flipPhase lost the reader's interrupt");
    }
}
