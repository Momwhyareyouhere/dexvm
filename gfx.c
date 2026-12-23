// Drawing and the window: android.graphics.Canvas draws with cairo into an
// image in memory; the window (SDL2) shows that image.
//
// A Canvas has a handle: its DrawTarget (0 = draw nothing, only count). The
// Java side sets the paint (color, style, line) with nPaint before each draw.
#include <SDL.h>
#include <cairo-ft.h>
#include <cairo.h>
#include <dlfcn.h>
#include <fontconfig/fontconfig.h>
#include <math.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include "vm.h"

#define ARG_I(n) ((int32_t)args[(n)])
#define ARG_J(n) ((int64_t)args[(n)])
#define ARG_F(n) bitsToFloat((uint32_t)args[(n)])
#define ARG_O(n) ((Object*)(uintptr_t)args[(n)])

static float bitsToFloat(uint32_t b) { float f; memcpy(&f, &b, 4); return f; }

typedef struct {
    cairo_surface_t* surface;
    cairo_t* cr;
    // the current paint
    uint32_t color;
    int style;             // Paint.Style: 0 FILL, 1 STROKE, 2 FILL_AND_STROKE
} DrawTarget;

static DrawTarget* target(uint64_t handle) { return (DrawTarget*)(uintptr_t)handle; }

static void setColor(cairo_t* cr, uint32_t c)
{
    cairo_set_source_rgba(cr, ((c >> 16) & 0xff) / 255.0, ((c >> 8) & 0xff) / 255.0, (c & 0xff) / 255.0, (c >> 24) / 255.0);
}

// Fills and/or strokes the current path, as the paint's style says
static void finish(DrawTarget* t)
{
    setColor(t->cr, t->color);
    if (t->style == 0) cairo_fill(t->cr);
    else if (t->style == 1) cairo_stroke(t->cr);
    else { cairo_fill_preserve(t->cr); cairo_stroke(t->cr); }
}

// ------------------------------------------------------------ Canvas

static void cv_create(uint64_t* args, uint64_t* ret)
{
    DrawTarget* t = calloc(1, sizeof *t);
    t->surface = cairo_image_surface_create(CAIRO_FORMAT_ARGB32, ARG_I(0), ARG_I(1));
    t->cr = cairo_create(t->surface);
    *ret = (uint64_t)(uintptr_t)t;
}

// nPaint(handle, color, style, strokeWidth, cap, join, antiAlias)
static void cv_paint(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    DrawTarget* t = target(args[0]);
    if (!t) return;
    t->color = (uint32_t)args[1];
    t->style = ARG_I(2);
    float w = ARG_F(3);
    // a stroke width of 0 is a "hairline": one pixel, whatever the scale
    if (w <= 0) {
        double ux = 1, uy = 0;
        cairo_device_to_user_distance(t->cr, &ux, &uy);
        w = (float)hypot(ux, uy);
    }
    cairo_set_line_width(t->cr, w);
    cairo_set_line_cap(t->cr, (cairo_line_cap_t)ARG_I(4));       // BUTT, ROUND, SQUARE: the same order
    cairo_set_line_join(t->cr, (cairo_line_join_t)ARG_I(5));     // MITER, ROUND, BEVEL: the same order
    cairo_set_antialias(t->cr, ARG_I(6) ? CAIRO_ANTIALIAS_DEFAULT : CAIRO_ANTIALIAS_NONE);
}

static void cv_save(uint64_t* args, uint64_t* ret) { (void)ret; if (target(args[0])) cairo_save(target(args[0])->cr); }
static void cv_restore(uint64_t* args, uint64_t* ret) { (void)ret; if (target(args[0])) cairo_restore(target(args[0])->cr); }

// A layer: drawing goes into a separate image, later blended in with an alpha
static void cv_pushLayer(uint64_t* args, uint64_t* ret) { (void)ret; if (target(args[0])) cairo_push_group(target(args[0])->cr); }
static void cv_popLayer(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    DrawTarget* t = target(args[0]);
    if (!t) return;
    cairo_pop_group_to_source(t->cr);
    cairo_paint_with_alpha(t->cr, ARG_I(1) / 255.0);
}

static void cv_translate(uint64_t* args, uint64_t* ret) { (void)ret; if (target(args[0])) cairo_translate(target(args[0])->cr, ARG_F(1), ARG_F(2)); }
static void cv_scale(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    DrawTarget* t = target(args[0]);
    float sx = ARG_F(1), sy = ARG_F(2);
    if (!t) return;
    // cairo cannot work with a scale of 0 (nothing would be visible anyway)
    if (sx == 0) sx = 1e-6f;
    if (sy == 0) sy = 1e-6f;
    cairo_scale(t->cr, sx, sy);
}
static void cv_rotate(uint64_t* args, uint64_t* ret) { (void)ret; if (target(args[0])) cairo_rotate(target(args[0])->cr, ARG_F(1) * M_PI / 180.0); }

// nConcat(handle, float[9]): Android's matrix (row by row)
static void cv_concat(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    DrawTarget* t = target(args[0]);
    ArrayObject* a = (ArrayObject*)ARG_O(1);
    if (!t || !a || a->length < 9) return;
    float* m = (float*)a->data;
    cairo_matrix_t cm;
    cairo_matrix_init(&cm, m[0], m[3], m[1], m[4], m[2], m[5]);
    cairo_transform(t->cr, &cm);
}

static void cv_clipRect(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    DrawTarget* t = target(args[0]);
    if (!t) return;
    float l = ARG_F(1), tp = ARG_F(2), r = ARG_F(3), b = ARG_F(4);
    cairo_rectangle(t->cr, l, tp, r - l, b - tp);
    cairo_clip(t->cr);
}

static void cv_drawColor(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    DrawTarget* t = target(args[0]);
    if (!t) return;
    setColor(t->cr, (uint32_t)args[1]);
    cairo_paint(t->cr);
}

static void cv_drawRect(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    DrawTarget* t = target(args[0]);
    if (!t) return;
    float l = ARG_F(1), tp = ARG_F(2), r = ARG_F(3), b = ARG_F(4);
    cairo_rectangle(t->cr, l, tp, r - l, b - tp);
    finish(t);
}

static void cv_drawOval(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    DrawTarget* t = target(args[0]);
    if (!t) return;
    float l = ARG_F(1), tp = ARG_F(2), r = ARG_F(3), b = ARG_F(4);
    if (r <= l || b <= tp) return;
    cairo_save(t->cr);
    cairo_translate(t->cr, (l + r) / 2, (tp + b) / 2);
    cairo_scale(t->cr, (r - l) / 2, (b - tp) / 2);
    cairo_new_path(t->cr);
    cairo_arc(t->cr, 0, 0, 1, 0, 2 * M_PI);
    cairo_restore(t->cr);                   // the path stays; the line width is not scaled
    finish(t);
}

static void cv_drawLine(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    DrawTarget* t = target(args[0]);
    if (!t) return;
    cairo_move_to(t->cr, ARG_F(1), ARG_F(2));
    cairo_line_to(t->cr, ARG_F(3), ARG_F(4));
    setColor(t->cr, t->color);
    cairo_stroke(t->cr);
}

// nDrawPath(handle, float[] ops, int length): see android.graphics.Path
static void cv_drawPath(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    DrawTarget* t = target(args[0]);
    ArrayObject* a = (ArrayObject*)ARG_O(1);
    int32_t n = ARG_I(2);
    if (!t || !a || n > a->length) return;
    float* p = (float*)a->data;
    cairo_new_path(t->cr);
    double cx = 0, cy = 0;
    for (int32_t i = 0; i < n;) {
        switch ((int)p[i]) {
        case 0: if (i + 3 > n) return; cairo_move_to(t->cr, p[i + 1], p[i + 2]); cx = p[i + 1]; cy = p[i + 2]; i += 3; break;
        case 1: if (i + 3 > n) return; cairo_line_to(t->cr, p[i + 1], p[i + 2]); cx = p[i + 1]; cy = p[i + 2]; i += 3; break;
        case 2: {                                     // quadratic: as a cubic
            if (i + 5 > n) return;
            double x1 = p[i + 1], y1 = p[i + 2], x2 = p[i + 3], y2 = p[i + 4];
            cairo_curve_to(t->cr, cx + 2.0 / 3 * (x1 - cx), cy + 2.0 / 3 * (y1 - cy),
                           x2 + 2.0 / 3 * (x1 - x2), y2 + 2.0 / 3 * (y1 - y2), x2, y2);
            cx = x2; cy = y2; i += 5;
            break;
        }
        case 3: if (i + 7 > n) return; cairo_curve_to(t->cr, p[i + 1], p[i + 2], p[i + 3], p[i + 4], p[i + 5], p[i + 6]); cx = p[i + 5]; cy = p[i + 6]; i += 7; break;
        case 4: cairo_close_path(t->cr); i += 1; break;
        default: return;
        }
    }
    finish(t);
}

// ------------------------------------------------------------ text (Android's Roboto: the system's sans-serif here)

static cairo_t* measurer(void)
{
    static cairo_t* cr;
    if (!cr) {
        cairo_surface_t* s = cairo_image_surface_create(CAIRO_FORMAT_ARGB32, 1, 1);
        cr = cairo_create(s);
    }
    return cr;
}

// The system's sans-serif found by fontconfig, per weight (0 regular, 1 light,
// 2 bold: Typeface.weight()), and after it the fonts fontconfig would fall
// back to: a character the first font lacks (an emoji, say) comes from the
// first one that has it. Each font is opened when first needed.
typedef struct {
    FcPattern* pattern;
    FcCharSet* chars;
    cairo_font_face_t* face;
} Font;
static Font* fontChain[3];
static int fontCount[3];
static int colorFont[3] = {-1, -1, -1};     // the colour emoji font in the chain, if there is one

static void loadChain(int weight)
{
    static const char* const patterns[3] = {"sans-serif:weight=80", "sans-serif:weight=50", "sans-serif:weight=200"};
    FcInit();
    FcPattern* p = FcNameParse((const FcChar8*)patterns[weight]);
    FcConfigSubstitute(NULL, p, FcMatchPattern);
    FcDefaultSubstitute(p);
    FcResult r;
    FcFontSet* set = FcFontSort(NULL, p, FcTrue, NULL, &r);
    int n = set ? set->nfont : 0;
    fontChain[weight] = calloc(n ? n : 1, sizeof(Font));
    for (int i = 0; i < n; i++) {
        Font* f = &fontChain[weight][fontCount[weight]];
        f->pattern = FcFontRenderPrepare(NULL, p, set->fonts[i]);
        if (!f->pattern) continue;
        FcCharSet* cs;
        if (FcPatternGetCharSet(f->pattern, FC_CHARSET, 0, &cs) == FcResultMatch) f->chars = FcCharSetCopy(cs);
        FcBool color;
        // (a colour font that has 😀: other colour fonts, such as music notation, are not for emoji)
        if (colorFont[weight] < 0 && FcPatternGetBool(f->pattern, FC_COLOR, 0, &color) == FcResultMatch && color
            && f->chars && FcCharSetHasChar(f->chars, 0x1f600))
            colorFont[weight] = fontCount[weight];
        fontCount[weight]++;
    }
    if (set) FcFontSetDestroy(set);
    if (!fontCount[weight]) {                     // no fonts listed: let cairo pick as before
        fontChain[weight][0].pattern = FcPatternDuplicate(p);
        fontCount[weight] = 1;
    }
    FcPatternDestroy(p);
}

// Characters Android shows as (colour) emoji on their own: Unicode's
// Emoji_Presentation ones below U+1F000 (above it, nearly all are)
static int emojiByDefault(uint32_t c)
{
    static const uint32_t ranges[][2] = {
        {0x231a, 0x231b}, {0x23e9, 0x23ec}, {0x23f0, 0x23f0}, {0x23f3, 0x23f3}, {0x25fd, 0x25fe}, {0x2614, 0x2615},
        {0x2648, 0x2653}, {0x267f, 0x267f}, {0x2693, 0x2693}, {0x26a1, 0x26a1}, {0x26aa, 0x26ab}, {0x26bd, 0x26be},
        {0x26c4, 0x26c5}, {0x26ce, 0x26ce}, {0x26d4, 0x26d4}, {0x26ea, 0x26ea}, {0x26f2, 0x26f3}, {0x26f5, 0x26f5},
        {0x26fa, 0x26fa}, {0x26fd, 0x26fd}, {0x2705, 0x2705}, {0x270a, 0x270b}, {0x2728, 0x2728}, {0x274c, 0x274c},
        {0x274e, 0x274e}, {0x2753, 0x2755}, {0x2757, 0x2757}, {0x2795, 0x2797}, {0x27b0, 0x27b0}, {0x27bf, 0x27bf},
        {0x2b1b, 0x2b1c}, {0x2b50, 0x2b50}, {0x2b55, 0x2b55}};
    if (c >= 0x1f000 && c < 0x1fb00) return 1;
    for (size_t i = 0; i < sizeof ranges / sizeof ranges[0]; i++)
        if (c >= ranges[i][0] && c <= ranges[i][1]) return 1;
    return 0;
}

// Which font of the chain draws character c: an emoji (asked for with U+FE0F,
// or one by default) from the colour emoji font, anything else from the first
// font that has it (else the first)
static int fontFor(int weight, uint32_t c, int emoji)
{
    int cf = colorFont[weight];
    if (cf >= 0 && (emoji || emojiByDefault(c)) && fontChain[weight][cf].chars && FcCharSetHasChar(fontChain[weight][cf].chars, c))
        return cf;
    for (int i = 0; i < fontCount[weight]; i++)
        if (fontChain[weight][i].chars && FcCharSetHasChar(fontChain[weight][i].chars, c)) return i;
    return 0;
}

static void useFont(cairo_t* cr, int weight, int index, float size)
{
    Font* f = &fontChain[weight][index];
    if (!f->face) f->face = cairo_ft_font_face_create_for_pattern(f->pattern);
    cairo_set_font_face(cr, f->face);
    cairo_set_font_size(cr, size);
}

// The next character of UTF-8 text (bad bytes count as one character each)
static uint32_t nextChar(const unsigned char** p)
{
    const unsigned char* s = *p;
    uint32_t c = s[0];
    int n = c < 0x80 ? 0 : c >= 0xf0 ? 3 : c >= 0xe0 ? 2 : c >= 0xc0 ? 1 : 0;
    if (n == 0) { *p = s + 1; return c; }
    c &= 0x3f >> n;
    for (int i = 1; i <= n; i++) {
        if ((s[i] & 0xc0) != 0x80) { *p = s + 1; return 0xfffd; }
        c = c << 6 | (s[i] & 0x3f);
    }
    *p = s + n + 1;
    return c;
}

// Draws (if draw) or only measures text from x, y: runs of characters that
// share a font, one after the other. Returns the width. Without a text
// shaper, joined emoji (U+200D) show as their parts, and the emoji/text style
// selectors (U+FE0E, U+FE0F) are left out.
static double showText(cairo_t* cr, const char* text, float size, int weight, int draw, double x, double y)
{
    if (weight < 0 || weight > 2) weight = 0;
    if (!fontChain[weight]) loadChain(weight);
    size_t len = strlen(text);
    char* run = malloc(len + 1);
    double start = x;
    const unsigned char* p = (const unsigned char*)text;
    while (*p) {
        int font = -1;
        size_t n = 0;
        while (*p) {
            const unsigned char* at = p;
            uint32_t c = nextChar(&p);
            if (c == 0x200d || c == 0xfe0e || c == 0xfe0f) continue;
            const unsigned char* after = p;
            int f = fontFor(weight, c, nextChar(&after) == 0xfe0f);
            if (font >= 0 && f != font) { p = at; break; }
            font = f;
            memcpy(run + n, at, (size_t)(p - at));
            n += (size_t)(p - at);
        }
        if (font < 0) break;
        run[n] = 0;
        useFont(cr, weight, font, size);
        if (draw) {
            cairo_move_to(cr, x, y);
            cairo_show_text(cr, run);
        }
        cairo_text_extents_t e;
        cairo_text_extents(cr, run, &e);
        x += e.x_advance;
    }
    free(run);
    return x - start;
}

// nDrawText(handle, String text, float x, float baselineY, float size, int weight)
static void cv_drawText(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    DrawTarget* t = target(args[0]);
    if (!t || !ARG_O(1)) return;
    char* text = stringToUtf8(ARG_O(1));
    setColor(t->cr, t->color);
    showText(t->cr, text, ARG_F(4), ARG_I(5), 1, ARG_F(2), ARG_F(3));
    cairo_new_path(t->cr);
    free(text);
}

// Paint.nMeasureText(String text, float size, int weight): the advance width
static void paint_measureText(uint64_t* args, uint64_t* ret)
{
    float w = 0;
    if (ARG_O(0)) {
        char* text = stringToUtf8(ARG_O(0));
        w = (float)showText(measurer(), text, ARG_F(1), ARG_I(2), 0, 0, 0);
        free(text);
    }
    uint32_t b;
    memcpy(&b, &w, 4);
    *ret = b;
}

// Canvas.nWritePng(handle, String path): the picture as a PNG file
static void cv_writePng(uint64_t* args, uint64_t* ret)
{
    DrawTarget* t = target(args[0]);
    *ret = 0;
    if (!t || !ARG_O(1)) return;
    char* path = stringToUtf8(ARG_O(1));
    cairo_surface_flush(t->surface);
    *ret = cairo_surface_write_to_png(t->surface, path) == CAIRO_STATUS_SUCCESS;
    free(path);
}

// ------------------------------------------------------------ bitmaps
//
// A Bitmap's handle is a cairo image surface. PNG is decoded by cairo; JPEG by
// the system's libturbojpeg, loaded only when a JPEG is decoded (a PC without
// it shows no JPEG pictures, but everything else works).

typedef struct { const uint8_t* p; size_t left; } PngReader;
static cairo_status_t readPng(void* closure, unsigned char* out, unsigned int n)
{
    PngReader* r = closure;
    if (n > r->left) return CAIRO_STATUS_READ_ERROR;
    memcpy(out, r->p, n);
    r->p += n;
    r->left -= n;
    return CAIRO_STATUS_SUCCESS;
}

static cairo_surface_t* decodePng(const uint8_t* d, size_t n)
{
    PngReader r = {d, n};
    cairo_surface_t* s = cairo_image_surface_create_from_png_stream(readPng, &r);
    if (cairo_surface_status(s) != CAIRO_STATUS_SUCCESS) { cairo_surface_destroy(s); return NULL; }
    return s;
}

// The TurboJPEG functions used (the same in every libturbojpeg.so.0)
static struct {
    int tried;
    void* (*init)(void);
    int (*header)(void*, const unsigned char*, unsigned long, int*, int*, int*, int*);
    int (*decompress)(void*, const unsigned char*, unsigned long, unsigned char*, int, int, int, int, int);
    int (*destroy)(void*);
} tj;

static int loadTurboJpeg(void)
{
    if (!tj.tried) {
        tj.tried = 1;
        void* lib = dlopen("libturbojpeg.so.0", RTLD_NOW);
        if (!lib) lib = dlopen("libturbojpeg.so", RTLD_NOW);
        if (lib) {
            tj.init = (void* (*)(void))dlsym(lib, "tjInitDecompress");
            tj.header = (int (*)(void*, const unsigned char*, unsigned long, int*, int*, int*, int*))dlsym(lib, "tjDecompressHeader3");
            tj.decompress = (int (*)(void*, const unsigned char*, unsigned long, unsigned char*, int, int, int, int, int))dlsym(lib, "tjDecompress2");
            tj.destroy = (int (*)(void*))dlsym(lib, "tjDestroy");
        }
        if (!tj.init || !tj.header || !tj.decompress || !tj.destroy) {
            tj.init = NULL;
            fprintf(stderr, "dexvm: JPEG pictures need libturbojpeg (libjpeg-turbo): %s\n", lib ? "it is too old" : dlerror());
        }
    }
    return tj.init != NULL;
}

// A JPEG at 1/sample of its size (TurboJPEG scales by 1/2, 1/4, 1/8 while decoding)
static cairo_surface_t* decodeJpeg(const uint8_t* d, size_t n, int sample, int* w, int* h)
{
    if (!loadTurboJpeg()) return NULL;
    void* dec = tj.init();
    if (!dec) return NULL;
    int sub, colors;
    cairo_surface_t* s = NULL;
    if (tj.header(dec, d, n, w, h, &sub, &colors) == 0) {
        int dw = (*w + sample - 1) / sample, dh = (*h + sample - 1) / sample;
        s = cairo_image_surface_create(CAIRO_FORMAT_RGB24, dw, dh);
        cairo_surface_flush(s);
        enum { TJPF_BGRX = 3 };     // cairo's RGB24 in memory on the PC (little endian)
        if (tj.decompress(dec, d, n, cairo_image_surface_get_data(s), dw, cairo_image_surface_get_stride(s), dh, TJPF_BGRX, 0) != 0) {
            cairo_surface_destroy(s);
            s = NULL;
        } else {
            cairo_surface_mark_dirty(s);
        }
    }
    tj.destroy(dec);
    return s;
}

static cairo_surface_t* shrink(cairo_surface_t* s, int w, int h)
{
    int sw = cairo_image_surface_get_width(s), sh = cairo_image_surface_get_height(s);
    if (sw == w && sh == h) return s;
    cairo_surface_t* out = cairo_image_surface_create(cairo_image_surface_get_format(s), w, h);
    cairo_t* cr = cairo_create(out);
    cairo_scale(cr, w / (double)sw, h / (double)sh);
    cairo_set_source_surface(cr, s, 0, 0);
    cairo_pattern_set_filter(cairo_get_source(cr), CAIRO_FILTER_GOOD);
    cairo_paint(cr);
    cairo_destroy(cr);
    cairo_surface_destroy(s);
    return out;
}

// Bitmap.nDecode(byte[] data, int offset, int length, int sampleSize, int[] size):
// the picture's handle, 0 if it cannot be decoded. size gets its width and
// height. A negative sampleSize only reads the size (inJustDecodeBounds).
static void bm_decode(uint64_t* args, uint64_t* ret)
{
    *ret = 0;
    ArrayObject* a = (ArrayObject*)ARG_O(0);
    ArrayObject* size = (ArrayObject*)ARG_O(4);
    int off = ARG_I(1), len = ARG_I(2), sample = ARG_I(3);
    if (!a || !size || size->length < 2 || off < 0 || len < 0 || off + len > a->length) return;
    int boundsOnly = sample < 0;
    if (boundsOnly) sample = -sample;
    if (sample < 1) sample = 1;
    const uint8_t* d = (const uint8_t*)a->data + off;
    int w = 0, h = 0;
    cairo_surface_t* s = NULL;
    if (len >= 8 && memcmp(d, "\x89PNG", 4) == 0) {
        if (len >= 24) {                       // the IHDR chunk: width and height, big endian
            w = (int)((uint32_t)d[16] << 24 | d[17] << 16 | d[18] << 8 | d[19]);
            h = (int)((uint32_t)d[20] << 24 | d[21] << 16 | d[22] << 8 | d[23]);
        }
        if (!boundsOnly) s = decodePng(d, (size_t)len);
    } else if (len >= 3 && d[0] == 0xff && d[1] == 0xd8) {
        if (boundsOnly) {
            int sub, colors;
            if (loadTurboJpeg()) {
                void* dec = tj.init();
                if (dec) { if (tj.header(dec, d, (unsigned long)len, &w, &h, &sub, &colors) != 0) w = h = 0; tj.destroy(dec); }
            }
        } else {
            s = decodeJpeg(d, (size_t)len, sample > 8 ? 8 : sample, &w, &h);
        }
    } else {
        if (!boundsOnly) fprintf(stderr, "dexvm: a picture in a format other than PNG or JPEG cannot be shown\n");
        return;
    }
    int ow = (w + sample - 1) / sample, oh = (h + sample - 1) / sample;
    int32_t* out = (int32_t*)size->data;
    out[0] = ow;
    out[1] = oh;
    if (boundsOnly || !s) return;
    s = shrink(s, ow, oh);
    *ret = (uint64_t)(uintptr_t)s;
}

static void bm_free(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    if (args[0]) cairo_surface_destroy((cairo_surface_t*)(uintptr_t)args[0]);
}

// nDrawBitmap(handle, bitmap, src l t r b, dst l t r b, alpha): the source
// rectangle of the picture stretched into the destination one
static void cv_drawBitmap(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    DrawTarget* t = target(args[0]);
    cairo_surface_t* b = (cairo_surface_t*)(uintptr_t)args[1];
    if (!t || !b) return;
    float sl = ARG_F(2), st = ARG_F(3), sr = ARG_F(4), sb = ARG_F(5);
    float dl = ARG_F(6), dt = ARG_F(7), dr = ARG_F(8), db = ARG_F(9);
    int alpha = ARG_I(10);
    if (sr <= sl || sb <= st || dr <= dl || db <= dt || alpha <= 0) return;
    cairo_t* cr = t->cr;
    cairo_save(cr);
    cairo_rectangle(cr, dl, dt, dr - dl, db - dt);
    cairo_clip(cr);
    cairo_translate(cr, dl, dt);
    cairo_scale(cr, (dr - dl) / (sr - sl), (db - dt) / (sb - st));
    cairo_set_source_surface(cr, b, -sl, -st);
    cairo_pattern_set_filter(cairo_get_source(cr), CAIRO_FILTER_GOOD);
    cairo_pattern_set_extend(cairo_get_source(cr), CAIRO_EXTEND_PAD);   // no dark seam at the edges
    if (alpha >= 255) cairo_paint(cr);
    else cairo_paint_with_alpha(cr, alpha / 255.0);
    cairo_restore(cr);
}

// ------------------------------------------------------------ the window

static SDL_Window* window;
static SDL_Renderer* renderer;
static SDL_Texture* texture;
static DrawTarget* shown;          // what the window shows (for repainting it)

// WindowSurface.nOpen(width, height, String title): false if there is no display
static void win_open(uint64_t* args, uint64_t* ret)
{
    int w = ARG_I(0), h = ARG_I(1);
    char* title = ARG_O(2) ? stringToUtf8(ARG_O(2)) : strdup("dexvm");
    *ret = 0;
    if (SDL_Init(SDL_INIT_VIDEO) != 0) { fprintf(stderr, "dexvm: no window: %s\n", SDL_GetError()); free(title); return; }
    // the phone's pixels, shrunk if the screen is too small for them
    SDL_Rect usable;
    float scale = 1;
    if (SDL_GetDisplayUsableBounds(0, &usable) == 0 && h > usable.h - 60) scale = (usable.h - 60) / (float)h;
    window = SDL_CreateWindow(title, SDL_WINDOWPOS_CENTERED, SDL_WINDOWPOS_CENTERED, (int)(w * scale), (int)(h * scale),
                              SDL_WINDOW_RESIZABLE | SDL_WINDOW_ALLOW_HIGHDPI);
    free(title);
    if (!window) { fprintf(stderr, "dexvm: no window: %s\n", SDL_GetError()); return; }
    renderer = SDL_CreateRenderer(window, -1, SDL_RENDERER_ACCELERATED | SDL_RENDERER_PRESENTVSYNC);
    if (!renderer) renderer = SDL_CreateRenderer(window, -1, 0);
    SDL_SetHint(SDL_HINT_RENDER_SCALE_QUALITY, "linear");
    SDL_RenderSetLogicalSize(renderer, w, h);      // mouse positions come in phone pixels too
    texture = SDL_CreateTexture(renderer, SDL_PIXELFORMAT_ARGB8888, SDL_TEXTUREACCESS_STREAMING, w, h);
    SDL_StartTextInput();                          // typed text arrives as SDL_TEXTINPUT (any keyboard layout)
    *ret = texture != NULL;
}

// WindowSurface.nPresent(canvas handle): shows the canvas's picture
static void win_present(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    DrawTarget* t = args[0] ? target(args[0]) : shown;
    if (!t || !texture) return;
    shown = t;
    cairo_surface_flush(t->surface);
    SDL_UpdateTexture(texture, NULL, cairo_image_surface_get_data(t->surface), cairo_image_surface_get_stride(t->surface));
    SDL_RenderClear(renderer);
    SDL_RenderCopy(renderer, texture, NULL, NULL);
    SDL_RenderPresent(renderer);
}

// Typed text waiting to be handed out, as UTF-16 units (one per poll)
static uint16_t typed[64];
static int typedCount, typedNext;

// UTF-8 text from SDL into the typed units (a character beyond U+FFFF takes two)
static void queueText(const char* s)
{
    const unsigned char* p = (const unsigned char*)s;
    typedCount = typedNext = 0;
    while (*p && typedCount < 62) {
        uint32_t c;
        int n;
        if (*p < 0x80) { c = *p; n = 1; }
        else if ((*p & 0xe0) == 0xc0) { c = *p & 0x1f; n = 2; }
        else if ((*p & 0xf0) == 0xe0) { c = *p & 0x0f; n = 3; }
        else { c = *p & 0x07; n = 4; }
        for (int i = 1; i < n; i++) {
            if ((p[i] & 0xc0) != 0x80) { n = i; c = 0xfffd; break; }
            c = c << 6 | (p[i] & 0x3f);
        }
        p += n;
        if (c >= 0x10000) {
            c -= 0x10000;
            typed[typedCount++] = (uint16_t)(0xd800 + (c >> 10));
            typed[typedCount++] = (uint16_t)(0xdc00 + (c & 0x3ff));
        } else typed[typedCount++] = (uint16_t)c;
    }
}

// WindowSurface.nPoll(): the next input event, or -1. Packed as
// type << 40 | x << 20 | y; types: 0 quit, 1 press, 2 move (pressed), 3 release.
// Type 4: a typed UTF-16 unit in the low bits; 5: an Android key code
// (67 Backspace, 66 Enter) in the low bits.
static void win_poll(uint64_t* args, uint64_t* ret)
{
    (void)args;
    SDL_Event e;
    int64_t r = -1;
    if (typedNext < typedCount) { *ret = (uint64_t)((int64_t)4 << 40 | typed[typedNext++]); return; }
    while (r < 0 && SDL_PollEvent(&e)) {
        int type = -1, x = 0, y = 0;
        if (e.type == SDL_QUIT) type = 0;
        else if (e.type == SDL_MOUSEBUTTONDOWN && e.button.button == SDL_BUTTON_LEFT) { type = 1; x = e.button.x; y = e.button.y; }
        else if (e.type == SDL_MOUSEMOTION && (e.motion.state & SDL_BUTTON_LMASK)) { type = 2; x = e.motion.x; y = e.motion.y; }
        else if (e.type == SDL_MOUSEBUTTONUP && e.button.button == SDL_BUTTON_LEFT) { type = 3; x = e.button.x; y = e.button.y; }
        else if (e.type == SDL_KEYDOWN && e.key.keysym.sym == SDLK_ESCAPE) type = 0;
        else if (e.type == SDL_KEYDOWN && e.key.keysym.sym == SDLK_BACKSPACE) { r = (int64_t)5 << 40 | 67; break; }
        else if (e.type == SDL_KEYDOWN && (e.key.keysym.sym == SDLK_RETURN || e.key.keysym.sym == SDLK_KP_ENTER)) { r = (int64_t)5 << 40 | 66; break; }
        else if (e.type == SDL_KEYDOWN && e.key.keysym.sym == SDLK_UP) { r = (int64_t)5 << 40 | 19; break; }      // the D-pad
        else if (e.type == SDL_KEYDOWN && e.key.keysym.sym == SDLK_DOWN) { r = (int64_t)5 << 40 | 20; break; }
        else if (e.type == SDL_KEYDOWN && e.key.keysym.sym == SDLK_LEFT) { r = (int64_t)5 << 40 | 21; break; }
        else if (e.type == SDL_KEYDOWN && e.key.keysym.sym == SDLK_RIGHT) { r = (int64_t)5 << 40 | 22; break; }
        else if (e.type == SDL_TEXTINPUT) {
            queueText(e.text.text);
            if (typedNext < typedCount) { r = (int64_t)4 << 40 | typed[typedNext++]; break; }
        }
        else if (e.type == SDL_WINDOWEVENT && e.window.event == SDL_WINDOWEVENT_EXPOSED) win_present((uint64_t[]){0}, NULL);
        if (type >= 0) {
            if (x < 0) x = 0;
            if (y < 0) y = 0;
            r = (int64_t)type << 40 | (int64_t)(x & 0xfffff) << 20 | (y & 0xfffff);
        }
    }
    *ret = (uint64_t)r;
}

void registerGraphics(void)
{
#define N(name, sig, fn) {name, sig, fn, 1}
    static const NativeMethodDef canvas[] = {
        N("nCreate", "(II)J", cv_create), N("nPaint", "(JIIFIIZ)V", cv_paint),
        N("nSave", "(J)V", cv_save), N("nRestore", "(J)V", cv_restore),
        N("nPushLayer", "(J)V", cv_pushLayer), N("nPopLayer", "(JI)V", cv_popLayer),
        N("nTranslate", "(JFF)V", cv_translate), N("nScale", "(JFF)V", cv_scale), N("nRotate", "(JF)V", cv_rotate),
        N("nConcat", "(J[F)V", cv_concat), N("nClipRect", "(JFFFF)V", cv_clipRect),
        N("nDrawColor", "(JI)V", cv_drawColor), N("nDrawRect", "(JFFFF)V", cv_drawRect), N("nDrawOval", "(JFFFF)V", cv_drawOval),
        N("nDrawLine", "(JFFFF)V", cv_drawLine), N("nDrawPath", "(J[FI)V", cv_drawPath),
        N("nDrawText", "(JLjava/lang/String;FFFI)V", cv_drawText),
        N("nDrawBitmap", "(JJFFFFFFFFI)V", cv_drawBitmap), N("nWritePng", "(JLjava/lang/String;)Z", cv_writePng),
        {NULL, NULL, NULL, 0}};
    registerNatives("Landroid/graphics/Canvas;", canvas);
    static const NativeMethodDef paint[] = {N("nMeasureText", "(Ljava/lang/String;FI)F", paint_measureText), {NULL, NULL, NULL, 0}};
    registerNatives("Landroid/graphics/Paint;", paint);
    static const NativeMethodDef bitmap[] = {
        N("nDecode", "([BIII[I)J", bm_decode), N("nFree", "(J)V", bm_free), {NULL, NULL, NULL, 0}};
    registerNatives("Landroid/graphics/Bitmap;", bitmap);
    static const NativeMethodDef surface[] = {
        N("nOpen", "(IILjava/lang/String;)Z", win_open), N("nPresent", "(J)V", win_present), N("nPoll", "()J", win_poll),
        {NULL, NULL, NULL, 0}};
    registerNatives("Landroid/view/WindowSurface;", surface);
#undef N
}
