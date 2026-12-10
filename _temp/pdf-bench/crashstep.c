/* Steps through one PDF in PDFium, printing each step before it runs, to find where it dies. */
#include <stdio.h>
#include <string.h>
#include "fpdfview.h"
#include "fpdf_formfill.h"
#include "fpdf_text.h"
#define STEP(s) do { fprintf(stderr, "%s\n", s); fflush(stderr); } while (0)
int main(int argc, char **argv) {
  FPDF_InitLibrary();
  STEP("load");
  FPDF_DOCUMENT doc = FPDF_LoadDocument(argv[1], NULL);
  if (!doc) { printf("load failed, error %lu\n", FPDF_GetLastError()); return 0; }
  FPDF_FORMFILLINFO info; memset(&info, 0, sizeof info); info.version = 1;
  FPDF_FORMHANDLE form = FPDFDOC_InitFormFillEnvironment(doc, &info);
  int count = FPDF_GetPageCount(doc);
  printf("pages %d\n", count);
  for (int i = 0; i < count && i < 20; i++) {
    char label[64];
    snprintf(label, sizeof label, "page %d load", i); STEP(label);
    FPDF_PAGE page = FPDF_LoadPage(doc, i);
    FORM_OnAfterLoadPage(page, form);
    int w = (int)(FPDF_GetPageWidthF(page) * 2), h = (int)(FPDF_GetPageHeightF(page) * 2);
    FPDF_BITMAP bmp = FPDFBitmap_Create(w > 0 ? w : 1, h > 0 ? h : 1, 1);
    FPDFBitmap_FillRect(bmp, 0, 0, w, h, 0xFFFFFFFF);
    snprintf(label, sizeof label, "page %d render", i); STEP(label);
    FPDF_RenderPageBitmap(bmp, page, 0, 0, w, h, 0, FPDF_ANNOT);
    snprintf(label, sizeof label, "page %d forms", i); STEP(label);
    FPDF_FFLDraw(form, bmp, page, 0, 0, w, h, 0, FPDF_ANNOT);
    snprintf(label, sizeof label, "page %d text", i); STEP(label);
    FPDF_TEXTPAGE text = FPDFText_LoadPage(page);
    FPDFText_ClosePage(text);
    FPDFBitmap_Destroy(bmp);
    FORM_OnBeforeClosePage(page, form);
    FPDF_ClosePage(page);
  }
  FPDFDOC_ExitFormFillEnvironment(form);
  FPDF_CloseDocument(doc);
  printf("ok\n");
  return 0;
}
