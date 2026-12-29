package com.lithub.android.core.designsystem.component

import coil3.ImageLoader
import coil3.decode.DecodeResult
import coil3.decode.Decoder
import coil3.decode.ImageSource
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import coil3.size.Size
import coil3.svg.SvgDecoder
import okio.Buffer
import okio.BufferedSource

/**
 * Coil 3 [Decoder] wrapping [SvgDecoder] that:
 * 1. Normalizes SVG decode dimensions so responsive (`width="100%"`), small-`viewBox`, and
 *    explicit-size SVGs decode at crisp, properly proportioned dimensions instead of tiny stamps.
 * 2. Rewrites forced-light SVG XML for dark theme according to [SvgDarkThemeExtraKey] and
 *    [SvgAdaptationModeExtraKey] before rasterization.
 */
class DarkModeSvgDecoder(
    private val source: ImageSource,
    private val options: Options,
    private val isDarkTheme: Boolean,
    private val mode: SvgAdaptationMode,
    private val useViewBoundsAsIntrinsicSize: Boolean = true,
    private val renderToBitmap: Boolean = true,
    private val scaleToDensity: Boolean = false,
) : Decoder {
    override suspend fun decode(): DecodeResult? {
        // For payloads larger than MAX_REWRITE_BYTES, skip XML rewriting/adaptation and stream
        // the original source straight to SvgDecoder instead of materializing the whole file.
        val exceedsRewriteLimit =
            source
                .source()
                .peek()
                .request(MAX_REWRITE_BYTES.toLong() + 1L)
        if (exceedsRewriteLimit) {
            return SvgDecoder(
                source = source,
                options = options,
                useViewBoundsAsIntrinsicSize = useViewBoundsAsIntrinsicSize,
                renderToBitmap = renderToBitmap,
                scaleToDensity = scaleToDensity,
            ).decode()
        }

        val bytes =
            source.use { imageSource ->
                imageSource.source().readByteArray()
            }

        var effectiveOptions = options
        var effectiveUseViewBounds = useViewBoundsAsIntrinsicSize
        val finalBytes =
            if (bytes.size <= MAX_REWRITE_BYTES) {
                val rawBytes = bytes
                val rawXml = rawBytes.decodeToString()
                val normalizedXml =
                    SvgDarkModeRewriter.ensureViewBox(
                        SvgDarkModeRewriter.convertSimpleForeignObjectText(rawXml),
                    )
                val density = options.context.resources.displayMetrics.density
                val plan =
                    SvgDarkModeRewriter.resolveDecodePlan(
                        svgXml = normalizedXml,
                        density = density,
                        isOriginalSizeRequest = options.size == Size.ORIGINAL,
                    )
                effectiveUseViewBounds = plan.useViewBoundsAsIntrinsicSize
                if (plan.targetWidthPx != null && plan.targetHeightPx != null) {
                    effectiveOptions =
                        options.copy(
                            size = Size(plan.targetWidthPx, plan.targetHeightPx),
                        )
                }

                val adaptedXml =
                    if (isDarkTheme && mode != SvgAdaptationMode.OFF) {
                        SvgDarkModeRewriter.adaptWithProfile(
                            svgXml = normalizedXml,
                            isDarkTheme = true,
                            mode = mode,
                            profile = plan.profile,
                        )
                    } else {
                        normalizedXml
                    }
                if (adaptedXml === rawXml) rawBytes else adaptedXml.encodeToByteArray()
            } else {
                bytes
            }

        val buffer = Buffer().write(finalBytes)
        val adaptedSource =
            ImageSource(
                source = buffer,
                fileSystem = effectiveOptions.fileSystem,
            )
        return SvgDecoder(
            source = adaptedSource,
            options = effectiveOptions,
            useViewBoundsAsIntrinsicSize = effectiveUseViewBounds,
            renderToBitmap = renderToBitmap,
            scaleToDensity = scaleToDensity,
        ).decode()
    }

    class Factory(
        val useViewBoundsAsIntrinsicSize: Boolean = true,
        val renderToBitmap: Boolean = true,
        val scaleToDensity: Boolean = false,
    ) : Decoder.Factory {
        override fun create(
            result: SourceFetchResult,
            options: Options,
            imageLoader: ImageLoader,
        ): Decoder? {
            if (!isSvgPayload(result.mimeType, result.source.source())) {
                return null
            }

            val isDarkTheme = options.extras[SvgDarkThemeExtraKey] ?: false
            val mode = options.extras[SvgAdaptationModeExtraKey] ?: SvgAdaptationMode.AUTO

            return DarkModeSvgDecoder(
                source = result.source,
                options = options,
                isDarkTheme = isDarkTheme,
                mode = mode,
                useViewBoundsAsIntrinsicSize = useViewBoundsAsIntrinsicSize,
                renderToBitmap = renderToBitmap,
                scaleToDensity = scaleToDensity,
            )
        }

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            return other is Factory &&
                useViewBoundsAsIntrinsicSize == other.useViewBoundsAsIntrinsicSize &&
                renderToBitmap == other.renderToBitmap &&
                scaleToDensity == other.scaleToDensity
        }

        override fun hashCode(): Int {
            var result = useViewBoundsAsIntrinsicSize.hashCode()
            result = 31 * result + renderToBitmap.hashCode()
            result = 31 * result + scaleToDensity.hashCode()
            return result
        }
    }

    internal companion object {
        private const val MIME_TYPE_SVG = "image/svg+xml"
        private const val PEEK_HEADER_BYTES = 1024L
        private const val MAX_REWRITE_BYTES = 2 * 1024 * 1024

        internal fun isSvgPayload(
            mimeType: String?,
            source: BufferedSource,
        ): Boolean {
            if (mimeType != null && mimeType.substringBefore(';').trim().equals(MIME_TYPE_SVG, ignoreCase = true)) {
                return true
            }
            val peek = source.peek()
            peek.request(PEEK_HEADER_BYTES)
            val available = minOf(peek.buffer.size, PEEK_HEADER_BYTES)
            if (available <= 0L) return false
            val header = peek.buffer.clone().readUtf8(available)
            return header.contains("<svg", ignoreCase = true)
        }
    }
}
