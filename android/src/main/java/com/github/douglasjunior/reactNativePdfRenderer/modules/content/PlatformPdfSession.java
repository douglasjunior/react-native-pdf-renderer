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
import android.graphics.pdf.RenderParams;
import android.graphics.pdf.content.PdfPageGotoLinkContent;
import android.graphics.pdf.content.PdfPageImageContent;
import android.graphics.pdf.content.PdfPageLinkContent;
import android.graphics.pdf.content.PdfPageTextContent;
import android.graphics.pdf.models.PageMatchBounds;
import android.graphics.pdf.models.selection.PageSelection;
import android.graphics.pdf.models.selection.SelectionBoundary;
import android.os.Build;
import android.os.ParcelFileDescriptor;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.annotation.RequiresExtension;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Android 15+: {@code PdfRenderer} with annotations, page content and passwords. */
@RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
@RequiresExtension(extension = Build.VERSION_CODES.S, version = PdfSupport.S_EXT_PDF_CONTENT)
final class PlatformPdfSession extends PdfSession {
    private final PdfRenderer mRenderer;
    private final RenderParams mRenderParams = PdfRenderOptions.createRenderParams();

    PlatformPdfSession(ParcelFileDescriptor fileDescriptor, @Nullable String password) throws IOException {
        super(fileDescriptor);
        mRenderer = password == null
                ? new PdfRenderer(fileDescriptor)
                : new PdfRenderer(fileDescriptor, PdfRenderOptions.createLoadParams(password));
    }

    @Override
    public int getPageCount() {
        return mRenderer.getPageCount();
    }

    @NonNull
    @Override
    public PdfPage openPage(int index) {
        return new Page(mRenderer.openPage(index), mRenderParams);
    }

    @Override
    void closeRenderer() {
        mRenderer.close();
    }

    private static final class Page extends PdfPage implements PdfPageContentExtractor.Source {
        private final PdfRenderer.Page mPage;
        private final RenderParams mRenderParams;

        Page(PdfRenderer.Page page, RenderParams renderParams) {
            mPage = page;
            mRenderParams = renderParams;
        }

        @Override
        public int getIndex() {
            return mPage.getIndex();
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
            mPage.render(bitmap, null, null, mRenderParams);
        }

        @Nullable
        @Override
        public PdfPageContent readContent() {
            return PdfPageContentExtractor.extract(this);
        }

        @Override
        public List<PdfPageTextContent> getTextContents() {
            return mPage.getTextContents();
        }

        @Nullable
        @Override
        public PageSelection selectContent(SelectionBoundary start, SelectionBoundary stop) {
            return mPage.selectContent(start, stop);
        }

        @Override
        public List<PdfPageImageContent> getImageContents() {
            return mPage.getImageContents();
        }

        @Override
        public List<PdfPageGotoLinkContent> getGotoLinks() {
            return mPage.getGotoLinks();
        }

        @Override
        public List<PdfPageLinkContent> getLinkContents() {
            return mPage.getLinkContents();
        }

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
}
