/*
 * This file is part of SuperLyricApi.
 *
 * SuperLyricApi is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 2.1 of the License, or
 * (at your option) any later version.
 *
 * Copyright (C) 2025–2026 HChenX
 */
package com.hchen.superlyricapi;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * 冻结 v4 服务接口的方法顺序，事务号随声明顺序分配。
 */
public class V4AidlFreezeTest {
    private static final File SERVICE_AIDL = new File(
        "src/main/aidl/com/hchen/superlyricapi/v4/ISuperLyricService.aidl");
    private static final File LISTENER_AIDL = new File(
        "src/main/aidl/com/hchen/superlyricapi/v4/ILyricFrameListener.aidl");

    @Test
    public void serviceContractOnlyAppends() throws IOException {
        assertEquals(
            List.of(
                "int publish(in byte[] frame);",
                "void clear();",
                "int registerListener(in ILyricFrameListener listener);",
                "void unregisterListener(in ILyricFrameListener listener);",
                "byte[] latest();",
                "int getApiVersion();",
                "boolean isListenerRegistered(in ILyricFrameListener listener);"),
            methodLines(SERVICE_AIDL));
    }

    @Test
    public void listenerContractIsFrozen() throws IOException {
        assertEquals(
            List.of("void onFrame(in byte[] frame);"),
            methodLines(LISTENER_AIDL));
    }

    private static List<String> methodLines(File file) throws IOException {
        List<String> lines = new ArrayList<>();
        for (String raw : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
            String line = raw.trim();
            if (line.endsWith(";") && !line.startsWith("package") && !line.startsWith("import")
                && !line.startsWith("//")) {
                lines.add(line);
            }
        }
        return lines;
    }
}
