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
import android.graphics.pdf.RenderParams;
import android.graphics.pdf.content.PdfPageGotoLinkContent;
import android.graphics.pdf.content.PdfPageImageContent;
import android.graphics.pdf.content.PdfPageLinkContent;
import android.graphics.pdf.content.PdfPageTextContent;
import android.graphics.pdf.models.PageMatchBounds;
import android.graphics.pdf.models.selection.PageSelection;
import android.graphics.pdf.models.selection.SelectionBoundary;
import android.os.Build;

import androidx.annotation.Nullable;
import androidx.annotation.RequiresExtension;

import java.util.List;

/**
 * The methods {@code PdfRenderer.Page} (Android 15+) and {@code PdfRendererPreV.Page}
 * (Android 11-14) share. They are unrelated classes, so each session adapts its own.
 */
@RequiresExtension(extension = Build.VERSION_CODES.S, version = PdfSupport.S_EXT_PDF_CONTENT)
interface ContentPageApi {
    int getWidth();

    int getHeight();

    void render(Bitmap bitmap, RenderParams params);

    List<PdfPageTextContent> getTextContents();

    @Nullable
    PageSelection selectContent(SelectionBoundary start, SelectionBoundary stop);

    List<PdfPageImageContent> getImageContents();

    List<PdfPageGotoLinkContent> getGotoLinks();

    List<PdfPageLinkContent> getLinkContents();

    List<PageMatchBounds> searchText(String query);

    void close();
}
