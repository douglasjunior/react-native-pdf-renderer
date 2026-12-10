// MIT License

// Copyright (c) 2023 Douglas Nassif Roma Junior

// Permission is hereby granted, free of charge, to any person obtaining a copy
// of this software and associated documentation files (the "Software"), to deal
// in the Software without restriction, including without limitation the rights
// to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
// copies of the Software, and to permit persons to whom the Software is
// furnished to do so, subject to the following conditions:

// The above copyright notice and this permission notice shall be included in all
// copies or substantial portions of the Software.

// THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
// IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
// FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
// AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
// LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
// OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
// SOFTWARE.

package com.github.douglasjunior.reactNativePdfRenderer.modules.content;

import android.os.Build;
import android.os.ext.SdkExtensions;

/**
 * Runtime gates for the {@code android.graphics.pdf} features newer than the plain bitmap
 * renderer. Below these levels a feature is left out, never emulated.
 */
public final class PdfSupport {
    /**
     * S extension level that ships page content, {@code RenderParams}, {@code LoadParams} and,
     * on Android 11-14, {@code PdfRendererPreV}. Android 15+ always has it.
     */
    public static final int S_EXT_PDF_CONTENT = 13;
    /** S extension level that adds the stamp and free text render flags (Android 16 QPR2+). */
    public static final int S_EXT_PDF_ANNOTATIONS = 18;

    private static int sSExtensionVersion = -1;

    private PdfSupport() {
    }

    /**
     * {@code SdkExtensions} only exists on API 30+: on older versions the SDK_INT check must
     * come first, or the class lookup throws {@code NoClassDefFoundError}.
     */
    public static int getSExtensionVersion() {
        if (sSExtensionVersion >= 0) return sSExtensionVersion;
        int version = 0;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            version = SdkExtensions.getExtensionVersion(Build.VERSION_CODES.S);
        }
        sSExtensionVersion = version;
        return version;
    }

    /** {@code PdfRenderer} with page content (Android 15+). */
    public static boolean isPlatformContentAvailable() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM
                && getSExtensionVersion() >= S_EXT_PDF_CONTENT;
    }

    /** {@code PdfRendererPreV} (Android 11-14 with the PDF module updated by Google Play). */
    public static boolean isPreVAvailable() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                && Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM
                && getSExtensionVersion() >= S_EXT_PDF_CONTENT;
    }

    /** Whether page content (text, images, links) and passwords are available at all. */
    public static boolean isContentAvailable() {
        return isPlatformContentAvailable() || isPreVAvailable();
    }

    /** Stamp and free text annotations can be rendered. */
    public static boolean isExtendedAnnotationRenderingAvailable() {
        return isPlatformContentAvailable() && getSExtensionVersion() >= S_EXT_PDF_ANNOTATIONS;
    }
}
