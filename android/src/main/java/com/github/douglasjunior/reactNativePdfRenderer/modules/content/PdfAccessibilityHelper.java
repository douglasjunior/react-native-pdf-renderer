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

import android.content.res.Resources;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Bundle;
import android.view.View;
import android.view.accessibility.AccessibilityEvent;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.AccessibilityDelegateCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import androidx.customview.widget.ExploreByTouchHelper;

import com.github.douglasjunior.reactNativePdfRenderer.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Exposes the page content as virtual accessibility nodes of the page list.
 * <p>
 * Each page has the ids {@code pageIndex * IDS_PER_PAGE + item}: item 0 is the page itself
 * (with the image alternate texts, whose position is unknown), then come its text blocks and
 * its links. Actions on the list itself, such as scrolling, stay with its original delegate.
 */
public final class PdfAccessibilityHelper extends ExploreByTouchHelper {
    private static final int IDS_PER_PAGE = 4096;
    private static final int PAGE_ITEM = 0;

    public interface Host {
        void collectVisiblePages(List<PdfVisiblePage> out);

        int getPageCount();

        void onLinkActivated(PdfPageContent.Link link);
    }

    private final View mHostView;
    private final Host mHost;
    private final PdfContentManager mContent;
    @Nullable
    private final AccessibilityDelegateCompat mOriginal;
    private final List<PdfVisiblePage> mPages = new ArrayList<>();
    private final Runnable mInvalidateContent = this::invalidateContentNow;
    private boolean mInvalidatePosted;

    public PdfAccessibilityHelper(@NonNull View hostView, Host host, PdfContentManager content,
                                  @Nullable AccessibilityDelegateCompat original) {
        super(hostView);
        mHostView = hostView;
        mHost = host;
        mContent = content;
        mOriginal = original;
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(@NonNull View host, @NonNull AccessibilityNodeInfoCompat info) {
        if (mOriginal != null) {
            mOriginal.onInitializeAccessibilityNodeInfo(host, info);
        } else {
            super.onInitializeAccessibilityNodeInfo(host, info);
        }

        int pageCount = mHost.getPageCount();
        info.setContentDescription(host.getResources().getQuantityString(R.plurals.rn_pdf_renderer_document, pageCount, pageCount));
    }

    @Override
    public void onInitializeAccessibilityEvent(@NonNull View host, @NonNull AccessibilityEvent event) {
        if (mOriginal != null) {
            mOriginal.onInitializeAccessibilityEvent(host, event);
        } else {
            super.onInitializeAccessibilityEvent(host, event);
        }
    }

    @Override
    public boolean performAccessibilityAction(@NonNull View host, int action, @Nullable Bundle args) {
        if (mOriginal != null && mOriginal.performAccessibilityAction(host, action, args)) return true;

        return super.performAccessibilityAction(host, action, args);
    }

    /** Tells accessibility services the content changed, at most once per frame. */
    public void invalidateContent() {
        if (mInvalidatePosted) return;

        mInvalidatePosted = true;
        ViewCompat.postOnAnimation(mHostView, mInvalidateContent);
    }

    private void invalidateContentNow() {
        mInvalidatePosted = false;
        invalidateRoot();
    }

    @Override
    protected int getVirtualViewAt(float x, float y) {
        mHost.collectVisiblePages(mPages);
        for (PdfVisiblePage page : mPages) {
            if (!page.hostBounds.contains(x, y)) continue;

            PdfPageContent content = mContent.get(page.pageIndex);
            // From the last item, so links win over the text below them.
            for (int item = itemCount(content) - 1; item > PAGE_ITEM; item--) {
                RectF bounds = new RectF(itemBounds(page, content, item));
                page.pageToHost.mapRect(bounds);
                if (bounds.contains(x, y)) return virtualViewId(page.pageIndex, item);
            }
            return virtualViewId(page.pageIndex, PAGE_ITEM);
        }
        return INVALID_ID;
    }

    @Override
    protected void getVisibleVirtualViews(@NonNull List<Integer> virtualViewIds) {
        mHost.collectVisiblePages(mPages);
        Rect bounds = new Rect();
        for (PdfVisiblePage page : mPages) {
            PdfPageContent content = mContent.get(page.pageIndex);
            for (int item = PAGE_ITEM; item < itemCount(content); item++) {
                if (mapToHost(page, itemBounds(page, content, item), bounds)) {
                    virtualViewIds.add(virtualViewId(page.pageIndex, item));
                }
            }
        }
    }

    @Override
    protected void onPopulateNodeForVirtualView(int virtualViewId, @NonNull AccessibilityNodeInfoCompat node) {
        int pageIndex = virtualViewId / IDS_PER_PAGE;
        int item = virtualViewId % IDS_PER_PAGE;
        // Services refresh a node on their own, after scrolls and zooms: use where the page is now.
        mHost.collectVisiblePages(mPages);
        PdfVisiblePage page = findVisiblePage(pageIndex);
        PdfPageContent content = mContent.get(pageIndex);

        Rect bounds = new Rect();
        if (page == null || item >= itemCount(content) || !mapToHost(page, itemBounds(page, content, item), bounds)) {
            // The node left the screen between two accessibility queries.
            node.setContentDescription("");
            node.setBoundsInParent(new Rect(0, 0, 1, 1));
            return;
        }
        node.setBoundsInParent(bounds);

        PdfPageContent.Link link = findLink(content, item);
        if (item == PAGE_ITEM) {
            populatePageNode(node, pageIndex, content);
        } else if (link != null) {
            populateLinkNode(node, link);
        } else {
            node.setText(content.textBlocks.get(item - 1).text);
            node.setClassName("android.widget.TextView");
        }
    }

    @Override
    protected boolean onPerformActionForVirtualView(int virtualViewId, int action, @Nullable Bundle arguments) {
        if (action != AccessibilityNodeInfoCompat.ACTION_CLICK) return false;

        PdfPageContent content = mContent.get(virtualViewId / IDS_PER_PAGE);
        PdfPageContent.Link link = findLink(content, virtualViewId % IDS_PER_PAGE);
        if (link == null) return false;

        mHost.onLinkActivated(link);
        return true;
    }

    private void populatePageNode(AccessibilityNodeInfoCompat node, int pageIndex, @Nullable PdfPageContent content) {
        Resources resources = mHostView.getResources();
        int label = content == null ? R.string.rn_pdf_renderer_page_loading : R.string.rn_pdf_renderer_page;
        StringBuilder description = new StringBuilder(resources.getString(label, pageIndex + 1, mHost.getPageCount()));
        if (content != null) {
            for (String altText : content.imageAltTexts) {
                description.append(". ").append(resources.getString(R.string.rn_pdf_renderer_image, altText));
            }
        }

        node.setContentDescription(description);
        node.setClassName("android.view.View");
        node.setHeading(true);
    }

    private void populateLinkNode(AccessibilityNodeInfoCompat node, PdfPageContent.Link link) {
        Resources resources = mHostView.getResources();
        node.setContentDescription(link.url != null
                ? link.url
                : resources.getString(R.string.rn_pdf_renderer_link_to_page, link.destinationPage + 1));
        node.setRoleDescription(resources.getString(R.string.rn_pdf_renderer_link_role));
        node.setClassName("android.widget.Button");
        node.setClickable(true);
        node.addAction(AccessibilityNodeInfoCompat.ACTION_CLICK);
    }

    @Nullable
    private PdfVisiblePage findVisiblePage(int pageIndex) {
        for (PdfVisiblePage page : mPages) {
            if (page.pageIndex == pageIndex) return page;
        }
        return null;
    }

    private boolean mapToHost(PdfVisiblePage page, RectF pageRect, Rect out) {
        RectF hostRect = new RectF(pageRect);
        page.pageToHost.mapRect(hostRect);
        hostRect.roundOut(out);
        return out.intersect(0, 0, mHostView.getWidth(), mHostView.getHeight());
    }

    private static int virtualViewId(int pageIndex, int item) {
        return pageIndex * IDS_PER_PAGE + item;
    }

    private static int itemCount(@Nullable PdfPageContent content) {
        if (content == null) return 1;

        return Math.min(IDS_PER_PAGE, 1 + content.textBlocks.size() + content.links.size());
    }

    private static RectF itemBounds(PdfVisiblePage page, @Nullable PdfPageContent content, int item) {
        if (item == PAGE_ITEM || content == null) return new RectF(0, 0, page.pageWidth, page.pageHeight);

        int textIndex = item - 1;
        if (textIndex < content.textBlocks.size()) return content.textBlocks.get(textIndex).bounds;

        return content.links.get(textIndex - content.textBlocks.size()).unionBounds;
    }

    @Nullable
    private static PdfPageContent.Link findLink(@Nullable PdfPageContent content, int item) {
        if (content == null || item == PAGE_ITEM) return null;

        int linkIndex = item - 1 - content.textBlocks.size();
        return linkIndex >= 0 && linkIndex < content.links.size() ? content.links.get(linkIndex) : null;
    }
}
