// MIT License

// Copyright (c) 2025 Douglas Nassif Roma Junior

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

import type * as React from 'react';
import type { CodegenTypes, HostComponent, ViewProps } from 'react-native';
import { codegenNativeCommands, codegenNativeComponent } from 'react-native';

export type NativeParams = {
  source?: string;
  initialPageIndex?: CodegenTypes.Int32;
  singlePage: boolean;
  maxZoom: CodegenTypes.Float;
  password?: string;
};

type PageChangeEventPayload = {
  position: CodegenTypes.Int32;
  total: CodegenTypes.Int32;
};

type ScaleChangeEventPayload = {
  scale: CodegenTypes.Float;
};

type LinkPressEventPayload = {
  url: string;
};

// Codegen only accepts inline object literals and `T[]` arrays in event payloads.
// `status` is 'found', 'unsupported' or 'cancelled': every request gets exactly one.
type SearchResultEventPayload = {
  requestId: CodegenTypes.Int32;
  status: string;
  matches: {
    page: CodegenTypes.Int32;
    rects: {
      x: CodegenTypes.Float;
      y: CodegenTypes.Float;
      width: CodegenTypes.Float;
      height: CodegenTypes.Float;
    }[];
  }[];
};

type ErrorEventPayload = {
  reason: string;
};

export interface NativeProps extends ViewProps {
  maxPageResolution: CodegenTypes.Float;
  distanceBetweenPages: CodegenTypes.Float;
  selectable?: CodegenTypes.WithDefault<boolean, true>;
  params: NativeParams;
  onPageChange: CodegenTypes.BubblingEventHandler<PageChangeEventPayload>;
  onScaleChange: CodegenTypes.BubblingEventHandler<ScaleChangeEventPayload>;
  onError: CodegenTypes.BubblingEventHandler<ErrorEventPayload>;
  onLinkPress: CodegenTypes.BubblingEventHandler<LinkPressEventPayload>;
  onSearchResult: CodegenTypes.BubblingEventHandler<SearchResultEventPayload>;
}

interface NativeCommands {
  scrollToIndex: (
    viewRef: React.ElementRef<HostComponent<NativeProps>>,
    index: CodegenTypes.Int32,
    source: string,
  ) => void;
  search: (
    viewRef: React.ElementRef<HostComponent<NativeProps>>,
    requestId: CodegenTypes.Int32,
    query: string,
    highlight: boolean,
    // 0 means no limit.
    maxResults: CodegenTypes.Int32,
    source: string,
  ) => void;
  focusSearchMatch: (
    viewRef: React.ElementRef<HostComponent<NativeProps>>,
    index: CodegenTypes.Int32,
  ) => void;
  clearSearch: (viewRef: React.ElementRef<HostComponent<NativeProps>>) => void;
}

export const Commands: NativeCommands = codegenNativeCommands<NativeCommands>({
  supportedCommands: [
    'scrollToIndex',
    'search',
    'focusSearchMatch',
    'clearSearch',
  ],
});

export default codegenNativeComponent<NativeProps>(
  'RNPdfRendererView',
) as HostComponent<NativeProps>;
