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

import android.graphics.pdf.content.PdfPageGotoLinkContent;
import android.graphics.pdf.content.PdfPageImageContent;
import android.graphics.pdf.content.PdfPageLinkContent;
import android.graphics.pdf.content.PdfPageTextContent;
import android.graphics.pdf.models.selection.PageSelection;
import android.graphics.pdf.models.selection.SelectionBoundary;
import android.os.Build;

import androidx.annotation.Nullable;
import androidx.annotation.RequiresExtension;

import java.util.List;

/**
 * Reads an open page into a {@link PdfPageContent}. {@code PdfRenderer.Page} and
 * {@code PdfRendererPreV.Page} expose the same methods, so both are read through {@link Source}.
 */
@RequiresExtension(extension = Build.VERSION_CODES.S, version = PdfSupport.S_EXT_PDF_CONTENT)
final class PdfPageContentExtractor {

    interface Source {
        int getIndex();

        int getWidth();

        int getHeight();

        List<PdfPageTextContent> getTextContents();

        @Nullable
        PageSelection selectContent(SelectionBoundary start, SelectionBoundary stop);

        List<PdfPageImageContent> getImageContents();

        List<PdfPageGotoLinkContent> getGotoLinks();

        List<PdfPageLinkContent> getLinkContents();
    }

    private PdfPageContentExtractor() {
    }

    static PdfPageContent extract(Source page) {
        PdfPageContent content = new PdfPageContent(page.getIndex(), page.getWidth(), page.getHeight());
        readText(page, content);
        readImageAltTexts(page, content);
        readLinks(page, content);
        return content;
    }

    private static void readText(Source page, PdfPageContent content) {
        List<PdfPageTextContent> texts = page.getTextContents();
        PdfTextBlocks blocks = new PdfTextBlocks();
        if (hasBounds(texts)) {
            blocks.addAll(texts);
        } else {
            // The text can come without bounds: selecting all of it returns one rectangle per line.
            PageSelection selection = page.selectContent(new SelectionBoundary(0), new SelectionBoundary(textLength(texts)));
            if (selection != null) {
                blocks.addAll(selection.getSelectedTextContents());
            }
        }
        content.textBlocks.addAll(blocks.build());
    }

    private static void readImageAltTexts(Source page, PdfPageContent content) {
        for (PdfPageImageContent image : page.getImageContents()) {
            String altText = image.getAltText();
            if (altText != null && !altText.trim().isEmpty()) {
                content.imageAltTexts.add(altText.trim());
            }
        }
    }

    /** Links with a direct {@code /Dest} are not returned by the platform. */
    private static void readLinks(Source page, PdfPageContent content) {
        for (PdfPageGotoLinkContent link : page.getGotoLinks()) {
            int destinationPage = link.getDestination().getPageNumber();
            addIfValid(content, PdfPageContent.Link.internal(link.getBounds(), destinationPage));
        }

        for (PdfPageLinkContent link : page.getLinkContents()) {
            String url = link.getUri() == null ? null : link.getUri().toString();
            addIfValid(content, PdfPageContent.Link.external(link.getBounds(), url));
        }
    }

    private static void addIfValid(PdfPageContent content, @Nullable PdfPageContent.Link link) {
        if (link != null) {
            content.links.add(link);
        }
    }

    private static boolean hasBounds(List<PdfPageTextContent> texts) {
        for (PdfPageTextContent text : texts) {
            if (text.getBounds() != null && !text.getBounds().isEmpty()) return true;
        }
        return false;
    }

    private static int textLength(List<PdfPageTextContent> texts) {
        int length = 0;
        for (PdfPageTextContent text : texts) {
            length += text.getText() == null ? 0 : text.getText().length();
        }
        return length;
    }
}
