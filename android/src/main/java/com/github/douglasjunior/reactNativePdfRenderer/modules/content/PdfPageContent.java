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

import android.graphics.RectF;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * What one page exposes, in PDF points with a top-left origin (the space
 * {@code PdfRenderer.Page} reports).
 */
public final class PdfPageContent {
    public final int pageIndex;
    public final float pageWidth;
    public final float pageHeight;
    public final List<TextBlock> textBlocks = new ArrayList<>();
    /** Image alternate texts. The platform does not say where the images are. */
    public final List<String> imageAltTexts = new ArrayList<>();
    public final List<Link> links = new ArrayList<>();

    public PdfPageContent(int pageIndex, float pageWidth, float pageHeight) {
        this.pageIndex = pageIndex;
        this.pageWidth = pageWidth;
        this.pageHeight = pageHeight;
    }

    /** Topmost link under a point in page coordinates, or null. */
    @Nullable
    public Link findLinkAt(float x, float y) {
        for (int i = links.size() - 1; i >= 0; i--) {
            Link link = links.get(i);
            for (RectF rect : link.bounds) {
                if (rect.contains(x, y)) return link;
            }
        }
        return null;
    }

    public static final class TextBlock {
        public final String text;
        public final RectF bounds;

        public TextBlock(String text, RectF bounds) {
            this.text = text;
            this.bounds = bounds;
        }
    }

    /** Either an external link ({@link #url} set) or an internal one ({@link #destinationPage} >= 0). */
    public static final class Link {
        public final List<RectF> bounds;
        public final RectF unionBounds;
        @Nullable
        public final String url;
        public final int destinationPage;

        private Link(List<RectF> bounds, @Nullable String url, int destinationPage) {
            this.bounds = bounds;
            this.url = url;
            this.destinationPage = destinationPage;
            this.unionBounds = new RectF(bounds.get(0));
            for (int i = 1; i < bounds.size(); i++) {
                unionBounds.union(bounds.get(i));
            }
        }

        @Nullable
        static Link external(List<RectF> bounds, @Nullable String url) {
            if (bounds == null || bounds.isEmpty() || url == null || url.isEmpty()) return null;
            return new Link(bounds, url, -1);
        }

        @Nullable
        static Link internal(List<RectF> bounds, int destinationPage) {
            if (bounds == null || bounds.isEmpty() || destinationPage < 0) return null;
            return new Link(bounds, null, destinationPage);
        }
    }
}
