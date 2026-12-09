// Drawing and the window: android.graphics.Canvas draws with cairo into an
// image in memory; the window (SDL2) shows that image.
//
// A Canvas has a handle: its DrawTarget (0 = draw nothing, only count). The
// Java side sets the paint (color, style, line) with nPaint before each draw.
#include <SDL.h>
#include <cairo-ft.h>
#include <cairo.h>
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

// The system's sans-serif, regular or light, found by fontconfig (made once)
static void selectFont(cairo_t* cr, float size, int light)
{
    static cairo_font_face_t* faces[2];
    light = light != 0;
    if (!faces[light]) {
        FcInit();
        FcPattern* p = FcNameParse((const FcChar8*)(light ? "sans-serif:weight=50" : "sans-serif:weight=80"));
        faces[light] = cairo_ft_font_face_create_for_pattern(p);
        FcPatternDestroy(p);
    }
    cairo_set_font_face(cr, faces[light]);
    cairo_set_font_size(cr, size);
}

// nDrawText(handle, String text, float x, float baselineY, float size, boolean light)
static void cv_drawText(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    DrawTarget* t = target(args[0]);
    if (!t || !ARG_O(1)) return;
    char* text = stringToUtf8(ARG_O(1));
    selectFont(t->cr, ARG_F(4), ARG_I(5));
    cairo_move_to(t->cr, ARG_F(2), ARG_F(3));
    setColor(t->cr, t->color);
    cairo_show_text(t->cr, text);
    cairo_new_path(t->cr);
    free(text);
}

// Paint.nMeasureText(String text, float size, boolean light): the advance width
static void paint_measureText(uint64_t* args, uint64_t* ret)
{
    float w = 0;
    if (ARG_O(0)) {
        char* text = stringToUtf8(ARG_O(0));
        cairo_t* cr = measurer();
        selectFont(cr, ARG_F(1), ARG_I(2));
        cairo_text_extents_t e;
        cairo_text_extents(cr, text, &e);
        w = (float)e.x_advance;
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
        N("nDrawText", "(JLjava/lang/String;FFFZ)V", cv_drawText), N("nWritePng", "(JLjava/lang/String;)Z", cv_writePng),
        {NULL, NULL, NULL, 0}};
    registerNatives("Landroid/graphics/Canvas;", canvas);
    static const NativeMethodDef paint[] = {N("nMeasureText", "(Ljava/lang/String;FZ)F", paint_measureText), {NULL, NULL, NULL, 0}};
    registerNatives("Landroid/graphics/Paint;", paint);
    static const NativeMethodDef surface[] = {
        N("nOpen", "(IILjava/lang/String;)Z", win_open), N("nPresent", "(J)V", win_present), N("nPoll", "()J", win_poll),
        {NULL, NULL, NULL, 0}};
    registerNatives("Landroid/view/WindowSurface;", surface);
#undef N
}
