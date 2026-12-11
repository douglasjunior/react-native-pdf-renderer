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

package com.github.douglasjunior.reactNativePdfRenderer;

import android.graphics.RectF;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.facebook.react.bridge.Arguments;
import com.facebook.react.bridge.WritableMap;
import com.facebook.react.uimanager.events.Event;
import com.github.douglasjunior.reactNativePdfRenderer.modules.content.PdfSearchMatch;
import com.github.douglasjunior.reactNativePdfRenderer.modules.content.PdfSearchResult;
import com.github.douglasjunior.reactNativePdfRenderer.modules.search.PdfSearchStatus;

import java.util.Collections;
import java.util.List;

/** The events of the native view, with the payloads declared in the component spec. */
final class PdfRendererEvents {

    private PdfRendererEvents() {
    }

    static Event<?> pageChange(int surfaceId, int viewId, int position, int total) {
        var data = Arguments.createMap();
        data.putInt("position", position);
        data.putInt("total", total);
        return new PdfRendererEvent(surfaceId, viewId, "onPageChange", data, true);
    }

    static Event<?> scaleChange(int surfaceId, int viewId, float scale) {
        var data = Arguments.createMap();
        data.putDouble("scale", scale);
        return new PdfRendererEvent(surfaceId, viewId, "onScaleChange", data, true);
    }

    static Event<?> linkPress(int surfaceId, int viewId, String url) {
        var data = Arguments.createMap();
        data.putString("url", url);
        return new PdfRendererEvent(surfaceId, viewId, "onLinkPress", data, false);
    }

    static Event<?> error(int surfaceId, int viewId, String reason) {
        var data = Arguments.createMap();
        data.putString("reason", reason);
        return new PdfRendererEvent(surfaceId, viewId, "onError", data, false);
    }

    /** {@code result} is null unless the status is {@link PdfSearchStatus#FOUND}. */
    static Event<?> searchResult(int surfaceId, int viewId, int requestId, PdfSearchStatus status,
                                 @Nullable PdfSearchResult result) {
        var data = Arguments.createMap();
        data.putInt("requestId", requestId);
        data.putString("status", status.value);
        data.putString("matches", toMatchesJson(result == null ? Collections.emptyList() : result.matches));
        return new PdfRendererEvent(surfaceId, viewId, "onSearchResult", data, false);
    }

    /**
     * One array per match: {@code [page, x, y, width, height, ...]}, four numbers per line. A
     * single string is much cheaper to send than one native map per match and per rectangle.
     */
    private static String toMatchesJson(List<PdfSearchMatch> matches) {
        var json = new StringBuilder(matches.size() * 40).append('[');
        for (var i = 0; i < matches.size(); i++) {
            var match = matches.get(i);
            if (i > 0) json.append(',');
            json.append('[').append(match.pageIndex);
            for (RectF rect : match.rects) {
                appendNumber(json, rect.left);
                appendNumber(json, rect.top);
                appendNumber(json, rect.width());
                appendNumber(json, rect.height());
            }
            json.append(']');
        }
        return json.append(']').toString();
    }

    private static void appendNumber(StringBuilder json, float value) {
        json.append(',').append(Float.isFinite(value) ? value : 0);
    }

    /**
     * {@code coalesce}: React Native may drop this event for a newer one with the same name, which
     * suits state changes (page, scale). Every search result, link press and error must arrive.
     */
    private static final class PdfRendererEvent extends Event<PdfRendererEvent> {
        private final String mName;
        private final WritableMap mData;
        private final boolean mCoalesce;

        PdfRendererEvent(int surfaceId, int viewId, String name, WritableMap data, boolean coalesce) {
            super(surfaceId, viewId);
            mName = name;
            mData = data;
            mCoalesce = coalesce;
        }

        @Override
        public boolean canCoalesce() {
            return mCoalesce;
        }

        @NonNull
        @Override
        public String getEventName() {
            return mName;
        }

        @Override
        protected WritableMap getEventData() {
            return mData;
        }
    }
}
