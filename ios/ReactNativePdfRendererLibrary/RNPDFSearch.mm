//  MIT License
//
//  Copyright (c) 2023 Douglas Nassif Roma Junior
//
//  Permission is hereby granted, free of charge, to any person obtaining a copy
//  of this software and associated documentation files (the "Software"), to deal
//  in the Software without restriction, including without limitation the rights
//  to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
//  copies of the Software, and to permit persons to whom the Software is
//  furnished to do so, subject to the following conditions:
//
//  The above copyright notice and this permission notice shall be included in all
//  copies or substantial portions of the Software.
//
//  THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
//  IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
//  FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
//  AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
//  LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
//  OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
//  SOFTWARE.

#import "RNPDFSearch.h"

static NSString *const RNPDFFoundSelectionKey = @"PDFDocumentFoundSelection";

@implementation RNPDFSearchMatch

-(instancetype) initWithPageIndex:(NSUInteger) pageIndex rects:(NSArray<NSValue*>*) rects {
    self = [super init];
    if (self) {
        _pageIndex = pageIndex;
        _rects = [rects copy];
    }
    return self;
}

@end

@implementation RNPDFSearch {
    PDFDocument *_document;
    NSString *_query;
    NSUInteger _maxResults;
    NSMutableArray<PDFSelection*> *_matches;
    void (^_completion)(NSArray<PDFSelection*> *matches);
    BOOL _finding;
}

-(instancetype) initWithDocument:(PDFDocument*) document {
    self = [super init];
    if (self) {
        _document = document;
    }
    return self;
}

-(void) dealloc {
    [self cancel];
}

-(void) find:(NSString*) query
  maxResults:(NSUInteger) maxResults
  completion:(void (^)(NSArray<PDFSelection*> *matches)) completion {
    [self cancel];
    _query = query;
    _maxResults = maxResults;
    _matches = [NSMutableArray array];
    _completion = completion;

    if (_document.isFinding) {
        // A cancelled search is still ending: start after it, so none of its matches mix in.
        [NSNotificationCenter.defaultCenter addObserver:self selector:@selector(previousFindDidEnd:)
                                                   name:PDFDocumentDidEndFindNotification object:_document];
        return;
    }
    [self beginFind];
}

-(void) previousFindDidEnd:(NSNotification*) notification {
    [NSNotificationCenter.defaultCenter removeObserver:self name:PDFDocumentDidEndFindNotification object:_document];
    [self beginFind];
}

-(void) beginFind {
    NSNotificationCenter *center = NSNotificationCenter.defaultCenter;
    [center addObserver:self selector:@selector(didFindMatch:) name:PDFDocumentDidFindMatchNotification object:_document];
    [center addObserver:self selector:@selector(didEndFind:) name:PDFDocumentDidEndFindNotification object:_document];
    _finding = YES;
    [_document beginFindString:_query withOptions:NSCaseInsensitiveSearch];
}

-(void) cancel {
    if (_completion == nil) {
        return;
    }
    BOOL finding = _finding;
    // Stop observing first: cancelling posts the end notification.
    [self stopObserving];
    if (finding) {
        [_document cancelFindString];
    }
}

-(void) stopObserving {
    [NSNotificationCenter.defaultCenter removeObserver:self];
    _completion = nil;
    _finding = NO;
}

-(void) didFindMatch:(NSNotification*) notification {
    PDFSelection *selection = notification.userInfo[RNPDFFoundSelectionKey];
    if (selection == nil) {
        return;
    }
    [_matches addObject:selection];
    if (_maxResults > 0 && _matches.count >= _maxResults) {
        // Stop PDFKit early: cancelling posts the end notification, so stop observing first.
        // The completion can release this object, so keep what is needed after it.
        PDFDocument *document = _document;
        [self finish];
        [document cancelFindString];
    }
}

-(void) didEndFind:(NSNotification*) notification {
    [self finish];
}

-(void) finish {
    void (^completion)(NSArray<PDFSelection*> *matches) = _completion;
    NSArray<PDFSelection*> *matches = [_matches copy];
    [self stopObserving];
    completion(matches);
}

+(NSArray<RNPDFSearchMatch*>*) matchesFromSelections:(NSArray<PDFSelection*>*) matches inDocument:(PDFDocument*) document {
    NSMutableArray<RNPDFSearchMatch*> *descriptions = [NSMutableArray arrayWithCapacity:matches.count];
    for (PDFSelection *match in matches) {
        PDFPage *page = match.pages.firstObject;
        if (page == nil) {
            continue;
        }

        NSMutableArray<NSValue*> *rects = [NSMutableArray array];
        for (PDFSelection *line in match.selectionsByLine) {
            CGRect rect = [self displayedRect:[line boundsForPage:page] onPage:page];
            [rects addObject:[NSValue valueWithCGRect:rect]];
        }
        [descriptions addObject:[[RNPDFSearchMatch alloc] initWithPageIndex:[document indexForPage:page] rects:rects]];
    }
    return descriptions;
}

+(CGRect) displayedRect:(CGRect) rect onPage:(PDFPage*) page {
    // Page space to the displayed page: crop box origin at zero, rotation applied, y up.
    CGAffineTransform transform = [page transformForBox:kPDFDisplayBoxCropBox];
    CGRect displayedPage = CGRectApplyAffineTransform([page boundsForBox:kPDFDisplayBoxCropBox], transform);
    CGRect displayedRect = CGRectApplyAffineTransform(rect, transform);
    return CGRectMake(CGRectGetMinX(displayedRect) - CGRectGetMinX(displayedPage),
                      CGRectGetMaxY(displayedPage) - CGRectGetMaxY(displayedRect),
                      CGRectGetWidth(displayedRect),
                      CGRectGetHeight(displayedRect));
}

@end
