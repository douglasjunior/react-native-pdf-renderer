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

import android.annotation.SuppressLint;
import android.graphics.pdf.LoadParams;
import android.graphics.pdf.RenderParams;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresExtension;

@RequiresExtension(extension = Build.VERSION_CODES.S, version = PdfSupport.S_EXT_PDF_CONTENT)
final class PdfRenderOptions {
    // Missing from the compileSdk 35 stubs.
    private static final int FLAG_RENDER_STAMP_ANNOTATIONS = 1 << 3;
    private static final int FLAG_RENDER_FREETEXT_ANNOTATIONS = 1 << 4;

    private PdfRenderOptions() {
    }

    @NonNull
    @SuppressLint("WrongConstant")
    static RenderParams createRenderParams() {
        int flags = RenderParams.FLAG_RENDER_TEXT_ANNOTATIONS | RenderParams.FLAG_RENDER_HIGHLIGHT_ANNOTATIONS;
        if (PdfSupport.isExtendedAnnotationRenderingAvailable()) {
            flags |= FLAG_RENDER_STAMP_ANNOTATIONS | FLAG_RENDER_FREETEXT_ANNOTATIONS;
        }
        return new RenderParams.Builder(RenderParams.RENDER_MODE_FOR_DISPLAY).setRenderFlags(flags).build();
    }

    /** A password is ignored by documents that do not need one. */
    @NonNull
    static LoadParams createLoadParams(@Nullable String password) {
        LoadParams.Builder builder = new LoadParams.Builder();
        if (password != null) {
            builder.setPassword(password);
        }
        return builder.build();
    }
}
