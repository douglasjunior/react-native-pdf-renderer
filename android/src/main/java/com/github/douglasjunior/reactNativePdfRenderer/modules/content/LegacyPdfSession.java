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
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;

import androidx.annotation.NonNull;

import java.io.IOException;
import java.util.List;

/** Plain bitmap rendering, for devices without the PDF content APIs. */
final class LegacyPdfSession extends PdfSession {
    private final PdfRenderer mRenderer;

    LegacyPdfSession(ParcelFileDescriptor fileDescriptor) throws IOException {
        super(fileDescriptor);
        mRenderer = new PdfRenderer(fileDescriptor);
    }

    @Override
    public int getPageCount() {
        return mRenderer.getPageCount();
    }

    @NonNull
    @Override
    public PdfPage openPage(int index) {
        return new LegacyPdfPage(mRenderer.openPage(index));
    }

    @Override
    void closeRenderer() {
        mRenderer.close();
    }

    private static final class LegacyPdfPage extends PdfPage {
        private final PdfRenderer.Page mPage;

        LegacyPdfPage(PdfRenderer.Page page) {
            mPage = page;
        }

        @Override
        public int getWidth() {
            return mPage.getWidth();
        }

        @Override
        public int getHeight() {
            return mPage.getHeight();
        }

        @Override
        public void render(@NonNull Bitmap bitmap) {
            mPage.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
        }

        @NonNull
        @Override
        public PdfPageContent readContent(boolean includeText) {
            throw new UnsupportedOperationException("Page content needs PdfSupport.isContentAvailable()");
        }

        @NonNull
        @Override
        public List<List<RectF>> search(@NonNull String query) {
            throw new UnsupportedOperationException("Search needs PdfSupport.isContentAvailable()");
        }

        @Override
        public void close() {
            mPage.close();
        }
    }
}
