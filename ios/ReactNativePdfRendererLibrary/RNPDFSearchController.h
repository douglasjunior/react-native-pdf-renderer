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

#import <Foundation/Foundation.h>
#import <PDFKit/PDFKit.h>

#import "RNPDFSearch.h"

NS_ASSUME_NONNULL_BEGIN

/// How a search request ended. Each request ends exactly once.
typedef NS_ENUM(NSInteger, RNPDFSearchStatus) {
    RNPDFSearchStatusFound,
    RNPDFSearchStatusCancelled,
};

@protocol RNPDFSearchHost <NSObject>
/// The document most recently asked for, open or still loading.
-(NSString*) searchSource;
-(BOOL) isLoadingSource;
-(nullable PDFDocument*) document;
-(void) setHighlightedSelections:(nullable NSArray<PDFSelection*>*) selections;
-(void) searchDidFinish:(NSInteger) requestId status:(RNPDFSearchStatus) status matches:(NSArray<RNPDFSearchMatch*>*) matches;
@end

/// Runs the searches of one view and keeps their highlights. Every request ends with exactly
/// one `searchDidFinish:`: found, or cancelled by a new search, `clear` or a document change.
/// A request for a document that is not open yet waits for it. Main thread only.
@interface RNPDFSearchController : NSObject

-(instancetype) initWithHost:(id<RNPDFSearchHost>) host;

/// `maxResults`: stops after this many matches; 0 for no limit.
-(void) search:(NSString*) query
     requestId:(NSInteger) requestId
     highlight:(BOOL) highlight
    maxResults:(NSUInteger) maxResults
        source:(NSString*) source;
/// Before a document starts loading: only a request made for it keeps waiting.
-(void) sourceWillChange:(NSString*) source;
/// The document asked for is open, or closed when the source is empty.
-(void) sourceDidLoad;
-(void) sourceDidFail;
/// Cancels the pending requests and removes the highlights.
-(void) clear;
/// Marks a match of the last search and returns it, or nil when out of range.
-(nullable PDFSelection*) focusMatchAtIndex:(NSInteger) index;

@end

NS_ASSUME_NONNULL_END
