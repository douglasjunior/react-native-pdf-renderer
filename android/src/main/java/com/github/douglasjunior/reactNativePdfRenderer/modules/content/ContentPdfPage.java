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
import android.graphics.pdf.RenderParams;
import android.graphics.pdf.models.PageMatchBounds;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresExtension;

import java.util.ArrayList;
import java.util.List;

/** A page with annotations, content and search, on top of either platform renderer. */
@RequiresExtension(extension = Build.VERSION_CODES.S, version = PdfSupport.S_EXT_PDF_CONTENT)
final class ContentPdfPage extends PdfPage {
    private final ContentPageApi mPage;
    private final RenderParams mRenderParams;

    ContentPdfPage(ContentPageApi page, RenderParams renderParams) {
        mPage = page;
        mRenderParams = renderParams;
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
        mPage.render(bitmap, mRenderParams);
    }

    @NonNull
    @Override
    public PdfPageContent readContent(boolean includeText) {
        return PdfPageContentExtractor.extract(mPage, includeText);
    }

    @NonNull
    @Override
    public List<List<RectF>> search(@NonNull String query) {
        List<List<RectF>> matches = new ArrayList<>();
        for (PageMatchBounds match : mPage.searchText(query)) {
            matches.add(match.getBounds());
        }
        return matches;
    }

    @Override
    public void close() {
        mPage.close();
    }
}
