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

#import "RNPDFSearchController.h"

@interface RNPDFSearchRequest : NSObject
@property (nonatomic) NSInteger requestId;
@property (nonatomic, copy) NSString *query;
@property (nonatomic) BOOL highlight;
@property (nonatomic) NSUInteger maxResults;
@property (nonatomic, copy) NSString *source;
@end

@implementation RNPDFSearchRequest
@end

@implementation RNPDFSearchController {
    __weak id<RNPDFSearchHost> _host;
    RNPDFSearchRequest *_waiting;
    RNPDFSearchRequest *_running;
    RNPDFSearch *_search;
    NSArray<PDFSelection*> *_matches;
    BOOL _highlighted;
    NSInteger _focusedIndex;
}

-(instancetype) initWithHost:(id<RNPDFSearchHost>) host {
    self = [super init];
    if (self) {
        _host = host;
        _focusedIndex = -1;
    }
    return self;
}

-(void) search:(NSString*) query
     requestId:(NSInteger) requestId
     highlight:(BOOL) highlight
    maxResults:(NSUInteger) maxResults
        source:(NSString*) source {
    [self clear];
    RNPDFSearchRequest *request = [RNPDFSearchRequest new];
    request.requestId = requestId;
    request.query = query;
    request.highlight = highlight;
    request.maxResults = maxResults;
    request.source = source;

    if (![source isEqualToString:[_host searchSource]] || [_host isLoadingSource]) {
        _waiting = request;
    } else {
        [self start:request];
    }
}

-(void) sourceWillChange:(NSString*) source {
    [self cancelRunning];
    if (_waiting != nil && ![_waiting.source isEqualToString:source]) {
        [self cancelWaiting];
    }
    [self clearHighlights];
}

-(void) sourceDidLoad {
    RNPDFSearchRequest *request = _waiting;
    _waiting = nil;
    if (request != nil) {
        [self start:request];
    }
}

-(void) sourceDidFail {
    [self cancelWaiting];
}

-(void) clear {
    [self cancelWaiting];
    [self cancelRunning];
    [self clearHighlights];
}

-(nullable PDFSelection*) focusMatchAtIndex:(NSInteger) index {
    if (index < 0 || (NSUInteger) index >= _matches.count) {
        return nil;
    }
    _focusedIndex = index;
    [self updateHighlights];
    return _matches[index];
}

#pragma mark - Private

-(void) start:(RNPDFSearchRequest*) request {
    PDFDocument *document = [_host document];
    if (document == nil) {
        // Nothing open: the document failed to load or the source is empty.
        [_host searchDidFinish:request.requestId status:RNPDFSearchStatusCancelled matches:@[]];
        return;
    }

    _running = request;
    _search = [[RNPDFSearch alloc] initWithDocument:document];
    __weak RNPDFSearchController *weakSelf = self;
    [_search find:request.query maxResults:request.maxResults completion:^(NSArray<PDFSelection*> *selections) {
        [weakSelf describe:selections forRequest:request inDocument:document];
    }];
}

/// Converting thousands of matches takes a while, so it runs off the main thread. The request
/// stays running meanwhile and can still be cancelled.
-(void) describe:(NSArray<PDFSelection*>*) selections forRequest:(RNPDFSearchRequest*) request inDocument:(PDFDocument*) document {
    if (_running != request) {
        return;
    }
    _search = nil;
    __weak RNPDFSearchController *weakSelf = self;
    dispatch_async(dispatch_get_global_queue(QOS_CLASS_USER_INITIATED, 0), ^{
        UIColor *matchColor = [UIColor colorWithRed:1 green:0.84 blue:0 alpha:0.35];
        for (PDFSelection *selection in selections) {
            selection.color = matchColor;
        }
        NSArray<RNPDFSearchMatch*> *matches = [RNPDFSearch matchesFromSelections:selections inDocument:document];
        dispatch_async(dispatch_get_main_queue(), ^{
            [weakSelf finish:request selections:selections matches:matches];
        });
    });
}

-(void) finish:(RNPDFSearchRequest*) request selections:(NSArray<PDFSelection*>*) selections matches:(NSArray<RNPDFSearchMatch*>*) matches {
    if (_running != request) {
        return;
    }
    _running = nil;
    _matches = selections;
    _highlighted = request.highlight;
    _focusedIndex = -1;
    [self updateHighlights];
    [_host searchDidFinish:request.requestId status:RNPDFSearchStatusFound matches:matches];
}

-(void) cancelWaiting {
    RNPDFSearchRequest *request = _waiting;
    _waiting = nil;
    if (request != nil) {
        [_host searchDidFinish:request.requestId status:RNPDFSearchStatusCancelled matches:@[]];
    }
}

-(void) cancelRunning {
    RNPDFSearchRequest *request = _running;
    _running = nil;
    [_search cancel];
    _search = nil;
    if (request != nil) {
        [_host searchDidFinish:request.requestId status:RNPDFSearchStatusCancelled matches:@[]];
    }
}

-(void) clearHighlights {
    _matches = nil;
    _highlighted = NO;
    _focusedIndex = -1;
    [_host setHighlightedSelections:nil];
}

/// Without `highlight`, only the focused match is marked.
-(void) updateHighlights {
    NSMutableArray<PDFSelection*> *highlights = _highlighted ? [_matches mutableCopy] : [NSMutableArray array];
    if (_focusedIndex >= 0) {
        // A new selection object: PDFKit does not redraw a highlight whose color changed.
        PDFSelection *focused = [_matches[_focusedIndex] copy];
        focused.color = [UIColor colorWithRed:1 green:0.47 blue:0 alpha:0.5];
        [highlights addObject:focused];
    }
    [_host setHighlightedSelections:highlights];
}

@end
