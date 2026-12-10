/* Renders the first pages of a PDF with PDFium at 144 DPI, forms drawn, and prints timings as TSV.
   Usage: pdfium_bench <file.pdf> <max pages> */
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>
#include "fpdfview.h"
#include "fpdf_formfill.h"
static double now_ms(void) { struct timespec t; clock_gettime(CLOCK_MONOTONIC, &t); return t.tv_sec * 1e3 + t.tv_nsec / 1e6; }
int main(int argc, char **argv) {
  int max = atoi(argv[2]);
  FPDF_InitLibrary();
  double t0 = now_ms();
  FPDF_DOCUMENT doc = FPDF_LoadDocument(argv[1], NULL);
  if (!doc) { printf("open_failed\t%lu\n", FPDF_GetLastError()); return 0; }
  FPDF_FORMFILLINFO info; memset(&info, 0, sizeof info); info.version = 1;
  FPDF_FORMHANDLE form = FPDFDOC_InitFormFillEnvironment(doc, &info);
  int count = FPDF_GetPageCount(doc);
  printf("open_ms\t%.1f\npages\t%d\n", now_ms() - t0, count);
  for (int i = 0; i < count && i < max; i++) {
    double t = now_ms();
    FPDF_PAGE page = FPDF_LoadPage(doc, i);
    FORM_OnAfterLoadPage(page, form);
    int w = (int)(FPDF_GetPageWidthF(page) * 2), h = (int)(FPDF_GetPageHeightF(page) * 2);
    if (w < 1) w = 1; if (h < 1) h = 1;
    FPDF_BITMAP bmp = FPDFBitmap_Create(w, h, 1);
    FPDFBitmap_FillRect(bmp, 0, 0, w, h, 0xFFFFFFFF);
    FPDF_RenderPageBitmap(bmp, page, 0, 0, w, h, 0, FPDF_ANNOT);
    FPDF_FFLDraw(form, bmp, page, 0, 0, w, h, 0, FPDF_ANNOT);
    FPDFBitmap_Destroy(bmp);
    FORM_OnBeforeClosePage(page, form);
    FPDF_ClosePage(page);
    printf("page\t%d\t%.1f\n", i, now_ms() - t);
  }
  FPDFDOC_ExitFormFillEnvironment(form);
  FPDF_CloseDocument(doc);
  return 0;
}
