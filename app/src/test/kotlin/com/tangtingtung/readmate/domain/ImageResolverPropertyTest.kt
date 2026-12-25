package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.domain.model.CardImage
import com.tangtingtung.readmate.domain.model.FileType
import net.jqwik.api.Arbitraries
import net.jqwik.api.Arbitrary
import net.jqwik.api.ForAll
import net.jqwik.api.GenerationMode
import net.jqwik.api.Property
import net.jqwik.api.Provide
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotNull

/**
 * Property test: Image resolution precedence and totality.
 *
 * Design Property 1: For all (customPath, originalPath, fileType, broken),
 * [ImageResolver.resolve] returns a non-null [CardImage]; when [broken] is
 * true it returns [CardImage.Backup]; otherwise it returns [CardImage.Custom]
 * if customPath is present, [CardImage.Original] if originalPath is present,
 * else [CardImage.Backup].
 *
 * Validates: Requirements 11.2, 11.5, 11.6, 9.2
 */
class ImageResolverPropertyTest {

    // ── Arbitrary providers ───────────────────────────────────────────────────

    /**
     * Nullable String: roughly half null, half a non-empty string.
     * Using an integer index to stay in RANDOMIZED mode.
     */
    @Provide
    fun nullableStrings(): Arbitrary<String?> {
        val nullArbitrary: Arbitrary<String?> = Arbitraries.just(null)
        val stringArbitrary: Arbitrary<String?> =
            Arbitraries.strings().withCharRange('a', 'z').ofMinLength(1).ofMaxLength(32)
                .map { s -> s as String? }
        return Arbitraries.integers().between(0, 1).flatMap { choice ->
            if (choice == 0) nullArbitrary else stringArbitrary
        }
    }

    /** One of the eight FileType enum values, chosen uniformly at random. */
    @Provide
    fun fileTypes(): Arbitrary<FileType> =
        Arbitraries.of(*FileType.entries.toTypedArray())

    // ── Property ──────────────────────────────────────────────────────────────

    /**
     * Property 1 — ImageResolver.resolve is total and follows Custom → Original → Backup precedence.
     * Validates: Requirements 11.2, 11.5, 11.6, 9.2
     */
    @Property(tries = 500, generation = GenerationMode.RANDOMIZED)
    fun imageResolutionPrecedenceAndTotality(
        @ForAll("nullableStrings") customPath: String?,
        @ForAll("nullableStrings") originalPath: String?,
        @ForAll("fileTypes") fileType: FileType,
        @ForAll broken: Boolean,
    ) {
        val result = ImageResolver.resolve(customPath, originalPath, fileType, broken)

        // Totality: result is never null
        assertNotNull(result, "resolve() must never return null")

        when {
            broken -> {
                // Broken link always forces a Backup image, regardless of paths
                assertInstanceOf(
                    CardImage.Backup::class.java,
                    result,
                    "When broken=true, result must be CardImage.Backup " +
                        "(got ${result::class.simpleName} with customPath=$customPath, " +
                        "originalPath=$originalPath, type=$fileType)"
                )
            }

            customPath != null -> {
                // Custom cover takes priority when not broken
                assertInstanceOf(
                    CardImage.Custom::class.java,
                    result,
                    "When broken=false and customPath is present, result must be CardImage.Custom " +
                        "(got ${result::class.simpleName} with customPath=$customPath, " +
                        "originalPath=$originalPath, type=$fileType)"
                )
                val custom = result as CardImage.Custom
                assert(custom.path == customPath) {
                    "CardImage.Custom.path must equal customPath: expected=$customPath, got=${custom.path}"
                }
            }

            originalPath != null -> {
                // Original thumbnail is second in precedence
                assertInstanceOf(
                    CardImage.Original::class.java,
                    result,
                    "When broken=false, customPath=null, and originalPath is present, " +
                        "result must be CardImage.Original " +
                        "(got ${result::class.simpleName} with originalPath=$originalPath, type=$fileType)"
                )
                val original = result as CardImage.Original
                assert(original.path == originalPath) {
                    "CardImage.Original.path must equal originalPath: expected=$originalPath, got=${original.path}"
                }
            }

            else -> {
                // No custom or original path → fall back to Backup
                assertInstanceOf(
                    CardImage.Backup::class.java,
                    result,
                    "When broken=false, customPath=null, and originalPath=null, " +
                        "result must be CardImage.Backup " +
                        "(got ${result::class.simpleName} with type=$fileType)"
                )
                val backup = result as CardImage.Backup
                assert(backup.type == fileType) {
                    "CardImage.Backup.type must equal fileType: expected=$fileType, got=${backup.type}"
                }
            }
        }
    }
}
