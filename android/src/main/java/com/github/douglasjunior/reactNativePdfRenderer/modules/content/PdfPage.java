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

import android.graphics.Bitmap;
import android.graphics.RectF;

import androidx.annotation.NonNull;

import java.util.List;

/** A page opened from a {@link PdfSession}. Close it before opening another one. */
public abstract class PdfPage implements AutoCloseable {

    public abstract int getWidth();

    public abstract int getHeight();

    /** Draws the page scaled to the bitmap, with its annotations when the device supports them. */
    public abstract void render(@NonNull Bitmap bitmap);

    /**
     * Reads the links and, with {@code includeText}, the text and image descriptions.
     * Only on devices with page content, see {@link PdfSupport#isContentAvailable()}.
     */
    @NonNull
    public abstract PdfPageContent readContent(boolean includeText);

    /**
     * One list of rectangles per match, in page points. Only on devices with page content,
     * see {@link PdfSupport#isContentAvailable()}.
     */
    @NonNull
    public abstract List<List<RectF>> search(@NonNull String query);

    @Override
    public abstract void close();
}
