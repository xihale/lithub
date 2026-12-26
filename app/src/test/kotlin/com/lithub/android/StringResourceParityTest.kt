package com.lithub.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class StringResourceParityTest {
    private data class ModuleResourceSpec(
        val modulePath: String,
        val requiredPrefix: String?,
    )

    private val uiModules =
        listOf(
            ModuleResourceSpec(modulePath = "app", requiredPrefix = null),
            ModuleResourceSpec(modulePath = "core/designsystem", requiredPrefix = "designsystem_"),
            ModuleResourceSpec(modulePath = "feature/today", requiredPrefix = "today_"),
            ModuleResourceSpec(modulePath = "feature/inbox", requiredPrefix = "inbox_"),
            ModuleResourceSpec(modulePath = "feature/repo", requiredPrefix = "repo_"),
            ModuleResourceSpec(modulePath = "feature/pr", requiredPrefix = "pr_"),
            ModuleResourceSpec(modulePath = "feature/search", requiredPrefix = "search_"),
            ModuleResourceSpec(modulePath = "feature/user", requiredPrefix = "user_"),
        )

    private val formatSpecifierRegex = Regex("""%(\d+\$)?[-#+ 0,(]*\d*(\.\d+)?[bBhHsScCdoxXeEfgGaAtT]""")

    private fun findRepoRoot(): File {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null) {
            if (File(dir, "settings.gradle.kts").exists() &&
                File(dir, "app/src/main/res/values/strings.xml").exists()
            ) {
                return dir
            }
            dir = dir.parentFile
        }
        error("Could not locate repository root from ${System.getProperty("user.dir")}")
    }

    private fun parseStringsXml(file: File): Pair<Map<String, String>, List<String>> {
        assertTrue("Expected string resource file to exist: ${file.absolutePath}", file.exists())
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val result = LinkedHashMap<String, String>()
        val duplicates = mutableListOf<String>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            val translatable = el.getAttribute("translatable")
            if (translatable.equals("false", ignoreCase = true)) continue
            val name = el.getAttribute("name")
            if (result.containsKey(name)) {
                duplicates.add(name)
            }
            result[name] = el.textContent ?: ""
        }
        return result to duplicates
    }

    private fun extractFormatSpecifiers(value: String): List<String> =
        formatSpecifierRegex
            .findAll(value)
            .map { it.value }
            .sorted()
            .toList()

    @Test
    fun allUiModules_haveExactEnAndZhKeyParity_andValidSpecifiers() {
        val repoRoot = findRepoRoot()
        val allKeysAcrossModules = mutableMapOf<String, String>()

        for (spec in uiModules) {
            val enFile = File(repoRoot, "${spec.modulePath}/src/main/res/values/strings.xml")
            val zhFile = File(repoRoot, "${spec.modulePath}/src/main/res/values-zh/strings.xml")

            val (enStrings, enDuplicates) = parseStringsXml(enFile)
            val (zhStrings, zhDuplicates) = parseStringsXml(zhFile)

            assertTrue(
                "${spec.modulePath}: duplicate keys in values/strings.xml: $enDuplicates",
                enDuplicates.isEmpty(),
            )
            assertTrue(
                "${spec.modulePath}: duplicate keys in values-zh/strings.xml: $zhDuplicates",
                zhDuplicates.isEmpty(),
            )
            assertTrue(
                "${spec.modulePath}: values/strings.xml must not be empty",
                enStrings.isNotEmpty(),
            )

            val missingInZh = enStrings.keys - zhStrings.keys
            val extraInZh = zhStrings.keys - enStrings.keys
            assertEquals(
                "${spec.modulePath}: keys present in EN but missing in ZH: $missingInZh",
                emptySet<String>(),
                missingInZh,
            )
            assertEquals(
                "${spec.modulePath}: extra keys present in ZH but missing in EN: $extraInZh",
                emptySet<String>(),
                extraInZh,
            )

            for ((key, enValue) in enStrings) {
                val zhValue = zhStrings.getValue(key)
                assertTrue(
                    "${spec.modulePath}: EN value for '$key' must not be blank",
                    enValue.isNotBlank(),
                )
                assertTrue(
                    "${spec.modulePath}: ZH value for '$key' must not be blank",
                    zhValue.isNotBlank(),
                )

                val enSpecifiers = extractFormatSpecifiers(enValue)
                val zhSpecifiers = extractFormatSpecifiers(zhValue)
                assertEquals(
                    "${spec.modulePath}: format specifier mismatch for '$key' (EN='$enValue', ZH='$zhValue')",
                    enSpecifiers,
                    zhSpecifiers,
                )

                spec.requiredPrefix?.let { prefix ->
                    assertTrue(
                        "${spec.modulePath}: key '$key' must start with required module prefix '$prefix'",
                        key.startsWith(prefix),
                    )
                }

                val existingOwner = allKeysAcrossModules.putIfAbsent(key, spec.modulePath)
                assertTrue(
                    "Duplicate string key '$key' declared in both '$existingOwner' and '${spec.modulePath}'",
                    existingOwner == null,
                )
            }
        }
    }
}
