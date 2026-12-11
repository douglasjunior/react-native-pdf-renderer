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
//
//  Created by Douglas Nassif Roma Junior on 08/03/23.
//

#import <Foundation/Foundation.h>
#import <UIKit/UIKit.h>
#import <PDFKit/PDFKit.h>

#import "RNPDFSearchController.h"

NS_ASSUME_NONNULL_BEGIN

@class RNPDFView;

@protocol RNPDFViewEventDelegate <NSObject>
-(void) pdfView:(RNPDFView*) view didChangePage:(NSUInteger) pageIndex total:(NSUInteger) total;
-(void) pdfView:(RNPDFView*) view didChangeScale:(CGFloat) scale;
-(void) pdfView:(RNPDFView*) view didFailWithReason:(NSString*) reason;
-(void) pdfView:(RNPDFView*) view didPressLink:(NSString*) url;
-(void) pdfView:(RNPDFView*) view didFinishSearch:(NSInteger) requestId status:(RNPDFSearchStatus) status matches:(NSArray<RNPDFSearchMatch*>*) matches;
@end

@interface RNPDFView: PDFView

@property (nonatomic, weak, nullable) id<RNPDFViewEventDelegate> eventDelegate;

/// Opens the local file at `source`; an empty source closes the document.
-(void) loadSource:(NSString*) source
          password:(NSString*) password
  initialPageIndex:(NSInteger) initialPageIndex
        singlePage:(BOOL) singlePage
           maxZoom:(CGFloat) maxZoom;
-(void) setDistanceBetweenPages:(CGFloat) distance;
-(void) setSelectable:(BOOL) selectable;
-(void) scrollToIndex:(NSInteger) index source:(NSString*) source;
-(void) search:(NSString*) query
     requestId:(NSInteger) requestId
     highlight:(BOOL) highlight
    maxResults:(NSUInteger) maxResults
        source:(NSString*) source;
-(void) focusSearchMatch:(NSInteger) index;
-(void) clearSearch;

@end

NS_ASSUME_NONNULL_END
