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
package com.hchen.superlyricapi

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.lang.reflect.Modifier

/**
 * 冻结宿主的 Java 可见面，成员变化必须显式更新 abi.txt。
 */
class AbiTest {

    @Test
    fun publicAbiMatchesTheSnapshot() {
        val snapshot = loadSnapshot()
        val actual = LinkedHashSet<String>()
        for (type in snapshot.classes) {
            collect(Class.forName(type), actual)
        }

        if (snapshot.members != actual) {
            writeActual(snapshot.classes, actual)
        }
        assertEquals("public ABI changed, update abi.txt deliberately", snapshot.members, actual)
    }

    private fun collect(type: Class<*>, out: MutableSet<String>) {
        for (method in type.declaredMethods) {
            if (!isVisible(method.modifiers) || method.isSynthetic || method.isBridge) continue

            val parameters = method.parameterTypes.joinToString(",", "(", ")") { it.name }
            out += type.name + "#" + method.name + parameters + ":" + method.returnType.name
        }
        for (constructor in type.declaredConstructors) {
            if (!isVisible(constructor.modifiers) || constructor.isSynthetic) continue

            out += type.name + "#<init>" + constructor.parameterTypes.joinToString(",", "(", ")") { it.name }
        }
        for (field in type.declaredFields) {
            if (!isVisible(field.modifiers) || field.isSynthetic) continue

            out += type.name + "#" + field.name + ":" + field.type.name
        }
        for (nested in type.declaredClasses) {
            if (isVisible(nested.modifiers)) collect(nested, out)
        }
    }

    private fun isVisible(modifiers: Int): Boolean =
        Modifier.isPublic(modifiers) || Modifier.isProtected(modifiers)

    private class Snapshot(val classes: Set<String>, val members: Set<String>)

    private fun loadSnapshot(): Snapshot {
        val stream = AbiTest::class.java.getResourceAsStream("/abi.txt")
            ?: error("abi.txt is missing from the test resources")

        val classes = LinkedHashSet<String>()
        val members = LinkedHashSet<String>()
        stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            for (raw in lines) {
                val line = raw.trim()
                if (line.isEmpty()) continue

                if (line.startsWith("#")) {
                    val name = line.removePrefix("#").trim()
                    if (name.isNotEmpty()) classes += name
                    continue
                }
                members += line
            }
        }
        return Snapshot(classes, members)
    }

    private fun writeActual(classes: Set<String>, members: Set<String>) {
        val text = buildString {
            for (type in classes) appendLine("# " + type)
            for (member in members.sorted()) appendLine(member)
        }
        File("build/abi-actual.txt").writeText(text)
    }
}
