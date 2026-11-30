# SPDX-FileCopyrightText: The LineageOS Project
# SPDX-License-Identifier: Apache-2.0

# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# LightningOS: Camelot reads these private androidx.pdf fields by reflection
-keepclassmembers class androidx.pdf.viewer.fragment.PdfViewerFragment {
    androidx.pdf.data.DisplayData fileData;
    androidx.pdf.widget.ZoomView zoomView;
    androidx.pdf.viewer.PaginatedView paginatedView;
    androidx.pdf.viewer.PaginationModel paginationModel;
}
-keepclassmembers class androidx.pdf.widget.FastScrollView {
    androidx.pdf.widget.PageIndicator mPageIndicator;
    androidx.pdf.widget.ZoomView mZoomView;
    android.graphics.Rect mZoomViewBasePadding;
}
