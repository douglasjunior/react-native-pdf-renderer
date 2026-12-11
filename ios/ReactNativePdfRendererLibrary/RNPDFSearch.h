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

NS_ASSUME_NONNULL_BEGIN

/// One occurrence of a query. Each rect is one line of the match, in points from the top-left
/// corner of the page as it is displayed (crop box, after the page rotation).
@interface RNPDFSearchMatch : NSObject
@property (nonatomic, readonly) NSUInteger pageIndex;
@property (nonatomic, readonly) NSArray<NSValue*> *rects;
@end

/// One search over a document, run by PDFKit in the background. Main thread only.
@interface RNPDFSearch : NSObject

-(instancetype) initWithDocument:(PDFDocument*) document;

/// Cancels the running search, if any. The completion of a cancelled search never runs.
/// Stops after `maxResults` matches, in reading order; 0 for no limit.
-(void) find:(NSString*) query
  maxResults:(NSUInteger) maxResults
  completion:(void (^)(NSArray<PDFSelection*> *matches)) completion;
-(void) cancel;

+(NSArray<RNPDFSearchMatch*>*) matchesFromSelections:(NSArray<PDFSelection*>*) matches inDocument:(PDFDocument*) document;

@end

NS_ASSUME_NONNULL_END
