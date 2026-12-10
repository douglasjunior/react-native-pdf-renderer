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

import { RefObject, useCallback, useEffect, useMemo, useRef } from 'react';
import { NativeSyntheticEvent } from 'react-native';

import PdfRendererNative, {
  Commands,
  NativeParams,
} from './specs/RNPdfRendererViewNativeComponent';

/** One occurrence of the query, in reading order. */
export type PdfRendererViewSearchMatch = {
  /** 0-based index of the page. */
  page: number;
  /** One rectangle per line of the match. */
  rects: PdfRendererViewSearchRect[];
};

/** In PDF points, from the top-left corner of the page as it is displayed. */
export type PdfRendererViewSearchRect = {
  x: number;
  y: number;
  width: number;
  height: number;
};

export type PdfRendererViewSearchOptions = {
  /**
   * Highlights every match on the pages.
   *
   * Default: true
   */
  highlight?: boolean;
};

export type PdfRendererViewSearchErrorReason = 'unsupported' | 'cancelled';

export class PdfRendererViewSearchError extends Error {
  /**
   * - `'unsupported'`: this device cannot search.
   * - `'cancelled'`: a new search started, `clearSearch` was called, the document changed
   *   or the view was unmounted before the search finished.
   */
  readonly reason: PdfRendererViewSearchErrorReason;

  constructor(reason: PdfRendererViewSearchErrorReason) {
    super(
      reason === 'unsupported'
        ? 'Search is not supported on this device.'
        : 'The search was cancelled.',
    );
    this.name = 'PdfRendererViewSearchError';
    this.reason = reason;
  }
}

type SearchResultEventType = {
  requestId: number;
  supported: boolean;
  matches: ReadonlyArray<
    Readonly<{
      page: number;
      rects: ReadonlyArray<Readonly<PdfRendererViewSearchRect>>;
    }>
  >;
};

type PendingSearch = {
  resolve: (matches: PdfRendererViewSearchMatch[]) => void;
  reject: (error: PdfRendererViewSearchError) => void;
};

type NativeRef = RefObject<React.ComponentRef<typeof PdfRendererNative> | null>;

/**
 * Native commands cannot return values: each search sends a request id and the native view
 * answers with an `onSearchResult` event carrying it. Only the latest search is kept: the
 * native view cancels the previous one and so does this hook.
 */
export const useSearch = (nativeRef: NativeRef, params: NativeParams) => {
  const nextRequestId = useRef(1);
  const pendingSearch = useRef<{ requestId: number } & PendingSearch>(null);

  const cancelPendingSearch = useCallback(() => {
    pendingSearch.current?.reject(new PdfRendererViewSearchError('cancelled'));
    pendingSearch.current = null;
  }, []);

  useEffect(() => cancelPendingSearch, [params, cancelPendingSearch]);

  const search = useCallback(
    (query: string, { highlight = true }: PdfRendererViewSearchOptions = {}) =>
      new Promise<PdfRendererViewSearchMatch[]>((resolve, reject) => {
        cancelPendingSearch();
        if (!nativeRef.current) {
          reject(new PdfRendererViewSearchError('cancelled'));
          return;
        }
        if (query.length === 0) {
          Commands.clearSearch(nativeRef.current);
          resolve([]);
          return;
        }

        const requestId = nextRequestId.current++;
        pendingSearch.current = { requestId, resolve, reject };
        Commands.search(nativeRef.current, requestId, query, highlight);
      }),
    [nativeRef, cancelPendingSearch],
  );

  const focusSearchMatch = useCallback(
    (index: number) => {
      if (nativeRef.current) {
        Commands.focusSearchMatch(nativeRef.current, index);
      }
    },
    [nativeRef],
  );

  const clearSearch = useCallback(() => {
    cancelPendingSearch();
    if (nativeRef.current) {
      Commands.clearSearch(nativeRef.current);
    }
  }, [nativeRef, cancelPendingSearch]);

  const handleSearchResult = useCallback(
    (event: NativeSyntheticEvent<SearchResultEventType>) => {
      const { requestId, supported, matches } = event.nativeEvent;
      const pending = pendingSearch.current;
      if (pending?.requestId !== requestId) {
        return;
      }

      pendingSearch.current = null;
      if (!supported) {
        pending.reject(new PdfRendererViewSearchError('unsupported'));
        return;
      }

      pending.resolve(
        matches.map(match => ({
          page: match.page,
          rects: match.rects.map(rect => ({ ...rect })),
        })),
      );
    },
    [],
  );

  return useMemo(
    () => ({
      search,
      focusSearchMatch,
      clearSearch,
      handleSearchResult,
      cancelPendingSearch,
    }),
    [
      search,
      focusSearchMatch,
      clearSearch,
      handleSearchResult,
      cancelPendingSearch,
    ],
  );
};
