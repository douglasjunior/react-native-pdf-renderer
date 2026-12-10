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
import com.facebook.react.bridge.WritableArray;
import com.facebook.react.bridge.WritableMap;
import com.facebook.react.uimanager.events.Event;
import com.github.douglasjunior.reactNativePdfRenderer.modules.content.PdfSearchMatch;

import java.util.List;

/** The events of the native view, with the payloads declared in the component spec. */
final class PdfRendererEvents {

    private PdfRendererEvents() {
    }

    static Event<?> pageChange(int surfaceId, int viewId, int position, int total) {
        var data = Arguments.createMap();
        data.putInt("position", position);
        data.putInt("total", total);
        return new PdfRendererEvent(surfaceId, viewId, "onPageChange", data);
    }

    static Event<?> scaleChange(int surfaceId, int viewId, float scale) {
        var data = Arguments.createMap();
        data.putDouble("scale", scale);
        return new PdfRendererEvent(surfaceId, viewId, "onScaleChange", data);
    }

    static Event<?> linkPress(int surfaceId, int viewId, String url) {
        var data = Arguments.createMap();
        data.putString("url", url);
        return new PdfRendererEvent(surfaceId, viewId, "onLinkPress", data);
    }

    static Event<?> error(int surfaceId, int viewId, String reason) {
        var data = Arguments.createMap();
        data.putString("reason", reason);
        return new PdfRendererEvent(surfaceId, viewId, "onError", data);
    }

    /** {@code matches} is null when the device cannot search. */
    static Event<?> searchResult(int surfaceId, int viewId, int requestId, @Nullable List<PdfSearchMatch> matches) {
        var data = Arguments.createMap();
        data.putInt("requestId", requestId);
        data.putBoolean("supported", matches != null);
        data.putArray("matches", toMatchArray(matches));
        return new PdfRendererEvent(surfaceId, viewId, "onSearchResult", data);
    }

    private static WritableArray toMatchArray(@Nullable List<PdfSearchMatch> matches) {
        var array = Arguments.createArray();
        if (matches == null) return array;

        for (var match : matches) {
            var rects = Arguments.createArray();
            for (var rect : match.rects) {
                rects.pushMap(toRectMap(rect));
            }
            var item = Arguments.createMap();
            item.putInt("page", match.pageIndex);
            item.putArray("rects", rects);
            array.pushMap(item);
        }
        return array;
    }

    private static WritableMap toRectMap(RectF rect) {
        var map = Arguments.createMap();
        map.putDouble("x", rect.left);
        map.putDouble("y", rect.top);
        map.putDouble("width", rect.width());
        map.putDouble("height", rect.height());
        return map;
    }

    private static final class PdfRendererEvent extends Event<PdfRendererEvent> {
        private final String mName;
        private final WritableMap mData;

        PdfRendererEvent(int surfaceId, int viewId, String name, WritableMap data) {
            super(surfaceId, viewId);
            mName = name;
            mData = data;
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
