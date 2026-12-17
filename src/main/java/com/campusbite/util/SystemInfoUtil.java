package com.campusbite.util;

import com.campusbite.config.AppConstants;

/**
 * Inspects JVM runtime, Java bytecode version, and heap memory/garbage collection metrics.
 *
 * <p>Demonstrates Module 1 concepts: Java bytecode &amp; buzzwords, {@code static} methods,
 * primitive {@code long}/{@code double} calculations, and {@link System#gc()}.
 */
public final class SystemInfoUtil {

    private static final double BYTES_PER_MB = 1024.0 * 1024.0;

    private SystemInfoUtil() {
    }

    public static String getJavaVersion() {
        return System.getProperty("java.version", "Unknown");
    }

    public static String getBytecodeClassVersion() {
        return System.getProperty("java.class.version", "Unknown");
    }

    public static String getJvmSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append("Application      : ").append(AppConstants.APP_NAME)
          .append(" v").append(AppConstants.APP_VERSION).append('\n');
        sb.append("Java Version     : ").append(getJavaVersion()).append('\n');
        sb.append("JVM Vendor       : ").append(System.getProperty("java.vm.vendor", "Unknown")).append('\n');
        sb.append("Bytecode Version : ").append(getBytecodeClassVersion())
          .append(" (compiled .class format)").append('\n');
        sb.append("OS / Arch        : ").append(System.getProperty("os.name"))
          .append(" / ").append(System.getProperty("os.arch")).append('\n');
        sb.append("Active Thread    : ").append(Thread.currentThread().getName()).append('\n');
        sb.append("\nJava Buzzwords Demonstrated:\n");
        for (int i = 0; i < AppConstants.JAVA_BUZZWORDS.length; i++) {
            sb.append("  ").append(i + 1).append(". ").append(AppConstants.JAVA_BUZZWORDS[i]).append('\n');
        }
        return sb.toString();
    }

    public static String getMemorySnapshot() {
        Runtime rt = Runtime.getRuntime();
        long total = rt.totalMemory();
        long free = rt.freeMemory();
        long used = total - free;
        long max = rt.maxMemory();
        return String.format("Used: %.2f MB | Free: %.2f MB | Total: %.2f MB | Max: %.2f MB",
                used / BYTES_PER_MB, free / BYTES_PER_MB, total / BYTES_PER_MB, max / BYTES_PER_MB);
    }

    /**
     * Allocates a temporary buffer, clears its reference, and requests Garbage Collection
     * to demonstrate Module 1 object reference clearing and GC behavior.
     */
    public static String runGarbageCollectionDemo() {
        String before = getMemorySnapshot();
        byte[] tempBuffer = new byte[4 * 1024 * 1024]; // 4 MB temporary allocation
        tempBuffer[0] = 1;
        String afterAlloc = getMemorySnapshot();
        tempBuffer = null; // Clear reference so array becomes eligible for GC
        System.gc();
        String afterGc = getMemorySnapshot();
        return "Before Allocation : " + before + "\n"
             + "After 4MB Alloc   : " + afterAlloc + "\n"
             + "After null + GC   : " + afterGc;
    }
}
