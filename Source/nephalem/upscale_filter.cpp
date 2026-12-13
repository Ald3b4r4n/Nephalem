/**
 * @file nephalem/upscale_filter.cpp
 *
 * Nephalem: GPU upscaling filters for the SDL2 OpenGL / OpenGL ES 2 renderers.
 *
 * The EASU and RCAS shaders are GLSL ports of AMD FidelityFX Super Resolution 1.0
 * (ffx_fsr1.h), Copyright (c) 2021 Advanced Micro Devices, Inc., MIT License.
 * See docs/nephalem/THIRD_PARTY.md.
 *
 * Strategy: after SDL has updated the game texture, we flush SDL's command queue,
 * bind the SDL texture through SDL_GL_BindTexture and run our own shader passes on
 * SDL's GL context. All GL state we touch is saved and restored afterwards, so SDL's
 * internal state cache stays valid for the draws that follow (virtual gamepad, present).
 */
#include "nephalem/upscale_filter.hpp"

#include <algorithm>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <string>

#include "options.h"
#include "utils/log.hpp"
#include "utils/ui_fwd.h"

namespace devilution {
namespace nephalem {

#if !defined(USE_SDL1) && !defined(USE_SDL3) && !defined(PSP) && !defined(__vita__) && !defined(__3DS__) && !defined(__SWITCH__)
#define NEPHALEM_GL_FILTERS 1
#endif

#ifndef NEPHALEM_GL_FILTERS

void PrepareRendererHints()
{
}

bool PresentWithUpscaleFilter(SDL_Renderer * /*renderer*/, SDL_Texture * /*texture*/)
{
	return false;
}

#else

namespace {

// --- Minimal GL declarations (no GL headers needed, works for GL and GLES2) ---
using GLuint = unsigned int;
using GLint = int;
using GLenum = unsigned int;
using GLsizei = int;
using GLfloat = float;
using GLboolean = unsigned char;
using GLchar = char;
using GLbitfield = unsigned int;

#if defined(_WIN32) && !defined(_WIN64)
#define NEPHALEM_APIENTRY __stdcall
#else
#define NEPHALEM_APIENTRY
#endif

constexpr GLenum GL_FRAGMENT_SHADER = 0x8B30;
constexpr GLenum GL_VERTEX_SHADER = 0x8B31;
constexpr GLenum GL_COMPILE_STATUS = 0x8B81;
constexpr GLenum GL_LINK_STATUS = 0x8B82;
constexpr GLenum GL_TEXTURE_2D = 0x0DE1;
constexpr GLenum GL_TEXTURE0 = 0x84C0;
constexpr GLenum GL_ACTIVE_TEXTURE = 0x84E0;
constexpr GLenum GL_TEXTURE_BINDING_2D = 0x8069;
constexpr GLenum GL_FRAMEBUFFER = 0x8D40;
constexpr GLenum GL_FRAMEBUFFER_BINDING = 0x8CA6;
constexpr GLenum GL_COLOR_ATTACHMENT0 = 0x8CE0;
constexpr GLenum GL_FRAMEBUFFER_COMPLETE = 0x8CD5;
constexpr GLenum GL_CURRENT_PROGRAM = 0x8B8D;
constexpr GLenum GL_VIEWPORT = 0x0BA2;
constexpr GLenum GL_BLEND = 0x0BE2;
constexpr GLenum GL_SCISSOR_TEST = 0x0C11;
constexpr GLenum GL_ARRAY_BUFFER = 0x8892;
constexpr GLenum GL_ARRAY_BUFFER_BINDING = 0x8894;
constexpr GLenum GL_VERTEX_ATTRIB_ARRAY_ENABLED = 0x8622;
constexpr GLenum GL_VERTEX_ATTRIB_ARRAY_SIZE = 0x8623;
constexpr GLenum GL_VERTEX_ATTRIB_ARRAY_STRIDE = 0x8624;
constexpr GLenum GL_VERTEX_ATTRIB_ARRAY_TYPE = 0x8625;
constexpr GLenum GL_VERTEX_ATTRIB_ARRAY_NORMALIZED = 0x886A;
constexpr GLenum GL_VERTEX_ATTRIB_ARRAY_POINTER = 0x8645;
constexpr GLenum GL_VERTEX_ATTRIB_ARRAY_BUFFER_BINDING = 0x889F;
constexpr GLenum GL_RGBA = 0x1908;
constexpr GLenum GL_UNSIGNED_BYTE = 0x1401;
constexpr GLenum GL_FLOAT = 0x1406;
constexpr GLenum GL_TRIANGLE_STRIP = 0x0005;
constexpr GLenum GL_LINEAR = 0x2601;
constexpr GLenum GL_TEXTURE_MIN_FILTER = 0x2801;
constexpr GLenum GL_TEXTURE_MAG_FILTER = 0x2800;
constexpr GLenum GL_TEXTURE_WRAP_S = 0x2802;
constexpr GLenum GL_TEXTURE_WRAP_T = 0x2803;
constexpr GLenum GL_CLAMP_TO_EDGE = 0x812F;
constexpr GLboolean GL_FALSE = 0;

struct GlApi {
	GLuint(NEPHALEM_APIENTRY *CreateShader)(GLenum);
	void(NEPHALEM_APIENTRY *ShaderSource)(GLuint, GLsizei, const GLchar *const *, const GLint *);
	void(NEPHALEM_APIENTRY *CompileShader)(GLuint);
	void(NEPHALEM_APIENTRY *GetShaderiv)(GLuint, GLenum, GLint *);
	void(NEPHALEM_APIENTRY *GetShaderInfoLog)(GLuint, GLsizei, GLsizei *, GLchar *);
	void(NEPHALEM_APIENTRY *DeleteShader)(GLuint);
	GLuint(NEPHALEM_APIENTRY *CreateProgram)();
	void(NEPHALEM_APIENTRY *AttachShader)(GLuint, GLuint);
	void(NEPHALEM_APIENTRY *BindAttribLocation)(GLuint, GLuint, const GLchar *);
	void(NEPHALEM_APIENTRY *LinkProgram)(GLuint);
	void(NEPHALEM_APIENTRY *GetProgramiv)(GLuint, GLenum, GLint *);
	void(NEPHALEM_APIENTRY *GetProgramInfoLog)(GLuint, GLsizei, GLsizei *, GLchar *);
	void(NEPHALEM_APIENTRY *UseProgram)(GLuint);
	GLint(NEPHALEM_APIENTRY *GetUniformLocation)(GLuint, const GLchar *);
	void(NEPHALEM_APIENTRY *Uniform1i)(GLint, GLint);
	void(NEPHALEM_APIENTRY *Uniform1f)(GLint, GLfloat);
	void(NEPHALEM_APIENTRY *Uniform2f)(GLint, GLfloat, GLfloat);
	void(NEPHALEM_APIENTRY *VertexAttribPointer)(GLuint, GLint, GLenum, GLboolean, GLsizei, const void *);
	void(NEPHALEM_APIENTRY *EnableVertexAttribArray)(GLuint);
	void(NEPHALEM_APIENTRY *DisableVertexAttribArray)(GLuint);
	void(NEPHALEM_APIENTRY *GetVertexAttribiv)(GLuint, GLenum, GLint *);
	void(NEPHALEM_APIENTRY *GetVertexAttribPointerv)(GLuint, GLenum, void **);
	void(NEPHALEM_APIENTRY *BindBuffer)(GLenum, GLuint);
	void(NEPHALEM_APIENTRY *DrawArrays)(GLenum, GLint, GLsizei);
	void(NEPHALEM_APIENTRY *GetIntegerv)(GLenum, GLint *);
	GLboolean(NEPHALEM_APIENTRY *IsEnabled)(GLenum);
	void(NEPHALEM_APIENTRY *Enable)(GLenum);
	void(NEPHALEM_APIENTRY *Disable)(GLenum);
	void(NEPHALEM_APIENTRY *Viewport)(GLint, GLint, GLsizei, GLsizei);
	void(NEPHALEM_APIENTRY *ActiveTexture)(GLenum);
	void(NEPHALEM_APIENTRY *BindTexture)(GLenum, GLuint);
	void(NEPHALEM_APIENTRY *GenTextures)(GLsizei, GLuint *);
	void(NEPHALEM_APIENTRY *DeleteTextures)(GLsizei, const GLuint *);
	void(NEPHALEM_APIENTRY *TexImage2D)(GLenum, GLint, GLint, GLsizei, GLsizei, GLint, GLenum, GLenum, const void *);
	void(NEPHALEM_APIENTRY *TexParameteri)(GLenum, GLenum, GLint);
	void(NEPHALEM_APIENTRY *GetTexParameteriv)(GLenum, GLenum, GLint *);
	void(NEPHALEM_APIENTRY *GenFramebuffers)(GLsizei, GLuint *);
	void(NEPHALEM_APIENTRY *DeleteFramebuffers)(GLsizei, const GLuint *);
	void(NEPHALEM_APIENTRY *BindFramebuffer)(GLenum, GLuint);
	void(NEPHALEM_APIENTRY *FramebufferTexture2D)(GLenum, GLenum, GLenum, GLuint, GLint);
	GLenum(NEPHALEM_APIENTRY *CheckFramebufferStatus)(GLenum);
};

GlApi gl {};
bool glLoaded = false;
bool glFailed = false;
bool isGles = false;
SDL_Renderer *activeRenderer = nullptr;

template <typename T>
bool LoadProc(T &fn, const char *name, const char *alt = nullptr)
{
	void *ptr = SDL_GL_GetProcAddress(name);
	if (ptr == nullptr && alt != nullptr)
		ptr = SDL_GL_GetProcAddress(alt);
	fn = reinterpret_cast<T>(ptr);
	if (ptr == nullptr)
		LogError("Nephalem: missing GL function {}", name);
	return ptr != nullptr;
}

bool LoadGl()
{
	bool ok = true;
	ok &= LoadProc(gl.CreateShader, "glCreateShader");
	ok &= LoadProc(gl.ShaderSource, "glShaderSource");
	ok &= LoadProc(gl.CompileShader, "glCompileShader");
	ok &= LoadProc(gl.GetShaderiv, "glGetShaderiv");
	ok &= LoadProc(gl.GetShaderInfoLog, "glGetShaderInfoLog");
	ok &= LoadProc(gl.DeleteShader, "glDeleteShader");
	ok &= LoadProc(gl.CreateProgram, "glCreateProgram");
	ok &= LoadProc(gl.AttachShader, "glAttachShader");
	ok &= LoadProc(gl.BindAttribLocation, "glBindAttribLocation");
	ok &= LoadProc(gl.LinkProgram, "glLinkProgram");
	ok &= LoadProc(gl.GetProgramiv, "glGetProgramiv");
	ok &= LoadProc(gl.GetProgramInfoLog, "glGetProgramInfoLog");
	ok &= LoadProc(gl.UseProgram, "glUseProgram");
	ok &= LoadProc(gl.GetUniformLocation, "glGetUniformLocation");
	ok &= LoadProc(gl.Uniform1i, "glUniform1i");
	ok &= LoadProc(gl.Uniform1f, "glUniform1f");
	ok &= LoadProc(gl.Uniform2f, "glUniform2f");
	ok &= LoadProc(gl.VertexAttribPointer, "glVertexAttribPointer");
	ok &= LoadProc(gl.EnableVertexAttribArray, "glEnableVertexAttribArray");
	ok &= LoadProc(gl.DisableVertexAttribArray, "glDisableVertexAttribArray");
	ok &= LoadProc(gl.GetVertexAttribiv, "glGetVertexAttribiv");
	ok &= LoadProc(gl.GetVertexAttribPointerv, "glGetVertexAttribPointerv");
	ok &= LoadProc(gl.BindBuffer, "glBindBuffer", "glBindBufferARB");
	ok &= LoadProc(gl.DrawArrays, "glDrawArrays");
	ok &= LoadProc(gl.GetIntegerv, "glGetIntegerv");
	ok &= LoadProc(gl.IsEnabled, "glIsEnabled");
	ok &= LoadProc(gl.Enable, "glEnable");
	ok &= LoadProc(gl.Disable, "glDisable");
	ok &= LoadProc(gl.Viewport, "glViewport");
	ok &= LoadProc(gl.ActiveTexture, "glActiveTexture", "glActiveTextureARB");
	ok &= LoadProc(gl.BindTexture, "glBindTexture");
	ok &= LoadProc(gl.GenTextures, "glGenTextures");
	ok &= LoadProc(gl.DeleteTextures, "glDeleteTextures");
	ok &= LoadProc(gl.TexImage2D, "glTexImage2D");
	ok &= LoadProc(gl.TexParameteri, "glTexParameteri");
	ok &= LoadProc(gl.GetTexParameteriv, "glGetTexParameteriv");
	ok &= LoadProc(gl.GenFramebuffers, "glGenFramebuffers", "glGenFramebuffersEXT");
	ok &= LoadProc(gl.DeleteFramebuffers, "glDeleteFramebuffers", "glDeleteFramebuffersEXT");
	ok &= LoadProc(gl.BindFramebuffer, "glBindFramebuffer", "glBindFramebufferEXT");
	ok &= LoadProc(gl.FramebufferTexture2D, "glFramebufferTexture2D", "glFramebufferTexture2DEXT");
	ok &= LoadProc(gl.CheckFramebufferStatus, "glCheckFramebufferStatus", "glCheckFramebufferStatusEXT");
	return ok;
}

// ---------------------------------------------------------------------------
// Shaders
// ---------------------------------------------------------------------------

constexpr const char *VertexSource = R"(
attribute vec2 aPos;
attribute vec2 aUV;
varying vec2 vUV;
void main() {
	vUV = aUV;
	gl_Position = vec4(aPos, 0.0, 1.0);
}
)";

constexpr const char *FragmentHeader = R"(
#ifdef GL_ES
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
#endif
varying vec2 vUV;
uniform sampler2D uTex;
uniform vec2 uInSize;
uniform vec2 uOutSize;
uniform float uCon;
uniform float uSwapRB;
// The GLES2 renderer of SDL stores ARGB textures as RGBA bytes and swizzles in its own shader.
vec4 TEX(vec2 uv) { vec4 c = texture2D(uTex, uv); return uSwapRB > 0.5 ? c.bgra : c; }
)";

// AMD FSR 1.0 EASU (Edge Adaptive Spatial Upsampling), 12-tap, scalar port.
constexpr const char *EasuSource = R"(
vec3 T(vec2 p) { return TEX((p + 0.5) / uInSize).rgb; }
float L(vec3 c) { return c.b * 0.5 + (c.r * 0.5 + c.g); }

void easuSet(inout vec2 dir, inout float len, float w, float lA, float lB, float lC, float lD, float lE) {
	float lenX = max(abs(lD - lC), abs(lC - lB));
	lenX = 1.0 / max(lenX, 1.0 / 65536.0);
	float dirX = lD - lB;
	dir.x += dirX * w;
	lenX = clamp(abs(dirX) * lenX, 0.0, 1.0);
	lenX *= lenX;
	len += lenX * w;
	float lenY = max(abs(lE - lC), abs(lC - lA));
	lenY = 1.0 / max(lenY, 1.0 / 65536.0);
	float dirY = lE - lA;
	dir.y += dirY * w;
	lenY = clamp(abs(dirY) * lenY, 0.0, 1.0);
	lenY *= lenY;
	len += lenY * w;
}

void easuTap(inout vec3 aC, inout float aW, vec2 off, vec2 dir, vec2 len2, float lob, float clp, vec3 c) {
	vec2 v = vec2(off.x * dir.x + off.y * dir.y, off.x * (-dir.y) + off.y * dir.x);
	v *= len2;
	float d2 = min(v.x * v.x + v.y * v.y, clp);
	float wB = (2.0 / 5.0) * d2 - 1.0;
	float wA = lob * d2 - 1.0;
	wB *= wB;
	wA *= wA;
	wB = (25.0 / 16.0) * wB - (25.0 / 16.0 - 1.0);
	float w = wB * wA;
	aC += c * w;
	aW += w;
}

void main() {
	vec2 pp = vUV * uInSize - 0.5;
	vec2 fp = floor(pp);
	pp -= fp;
	vec3 b = T(fp + vec2(0.0, -1.0));
	vec3 c = T(fp + vec2(1.0, -1.0));
	vec3 e = T(fp + vec2(-1.0, 0.0));
	vec3 f = T(fp);
	vec3 g = T(fp + vec2(1.0, 0.0));
	vec3 h = T(fp + vec2(2.0, 0.0));
	vec3 i = T(fp + vec2(-1.0, 1.0));
	vec3 j = T(fp + vec2(0.0, 1.0));
	vec3 k = T(fp + vec2(1.0, 1.0));
	vec3 l = T(fp + vec2(2.0, 1.0));
	vec3 n = T(fp + vec2(0.0, 2.0));
	vec3 o = T(fp + vec2(1.0, 2.0));
	float bL = L(b); float cL = L(c); float eL = L(e); float fL = L(f);
	float gL = L(g); float hL = L(h); float iL = L(i); float jL = L(j);
	float kL = L(k); float lL = L(l); float nL = L(n); float oL = L(o);

	vec2 dir = vec2(0.0);
	float len = 0.0;
	easuSet(dir, len, (1.0 - pp.x) * (1.0 - pp.y), bL, eL, fL, gL, jL);
	easuSet(dir, len, pp.x * (1.0 - pp.y), cL, fL, gL, hL, kL);
	easuSet(dir, len, (1.0 - pp.x) * pp.y, fL, iL, jL, kL, nL);
	easuSet(dir, len, pp.x * pp.y, gL, jL, kL, lL, oL);

	vec2 dir2 = dir * dir;
	float dirR = dir2.x + dir2.y;
	bool zro = dirR < (1.0 / 32768.0);
	dirR = inversesqrt(max(dirR, 1.0e-12));
	if (zro) {
		dirR = 1.0;
		dir.x = 1.0;
	}
	dir *= dirR;
	len = len * 0.5;
	len *= len;
	float stretch = (dir.x * dir.x + dir.y * dir.y) / max(abs(dir.x), abs(dir.y));
	vec2 len2 = vec2(1.0 + (stretch - 1.0) * len, 1.0 - 0.5 * len);
	float lob = 0.5 + ((1.0 / 4.0 - 0.04) - 0.5) * len;
	float clp = 1.0 / lob;

	vec3 mn4 = min(min(f, g), min(j, k));
	vec3 mx4 = max(max(f, g), max(j, k));

	vec3 aC = vec3(0.0);
	float aW = 0.0;
	easuTap(aC, aW, vec2(0.0, -1.0) - pp, dir, len2, lob, clp, b);
	easuTap(aC, aW, vec2(1.0, -1.0) - pp, dir, len2, lob, clp, c);
	easuTap(aC, aW, vec2(-1.0, 1.0) - pp, dir, len2, lob, clp, i);
	easuTap(aC, aW, vec2(0.0, 1.0) - pp, dir, len2, lob, clp, j);
	easuTap(aC, aW, vec2(0.0, 0.0) - pp, dir, len2, lob, clp, f);
	easuTap(aC, aW, vec2(-1.0, 0.0) - pp, dir, len2, lob, clp, e);
	easuTap(aC, aW, vec2(1.0, 1.0) - pp, dir, len2, lob, clp, k);
	easuTap(aC, aW, vec2(2.0, 1.0) - pp, dir, len2, lob, clp, l);
	easuTap(aC, aW, vec2(2.0, 0.0) - pp, dir, len2, lob, clp, h);
	easuTap(aC, aW, vec2(1.0, 0.0) - pp, dir, len2, lob, clp, g);
	easuTap(aC, aW, vec2(1.0, 2.0) - pp, dir, len2, lob, clp, o);
	easuTap(aC, aW, vec2(0.0, 2.0) - pp, dir, len2, lob, clp, n);
	gl_FragColor = vec4(min(mx4, max(mn4, aC / aW)), 1.0);
}
)";

// AMD FSR 1.0 RCAS (Robust Contrast Adaptive Sharpening). uInSize = size of the texture being sharpened.
constexpr const char *RcasSource = R"(
vec3 S(vec2 p) { return TEX((p + 0.5) / uInSize).rgb; }
void main() {
	vec2 p = floor(vUV * uInSize);
	vec3 b = S(p + vec2(0.0, 1.0));
	vec3 d = S(p + vec2(-1.0, 0.0));
	vec3 e = S(p);
	vec3 f = S(p + vec2(1.0, 0.0));
	vec3 h = S(p + vec2(0.0, -1.0));
	vec3 mn4 = min(min(b, d), min(f, h));
	vec3 mx4 = max(max(b, d), max(f, h));
	vec3 hitMin = min(mn4, e) / max(4.0 * mx4, vec3(1.0e-5));
	vec3 hitMax = (1.0 - max(mx4, e)) / min(4.0 * mn4 - 4.0, vec3(-1.0e-5));
	vec3 lobeRGB = max(-hitMin, hitMax);
	float lobe = max(-0.1875, min(max(lobeRGB.r, max(lobeRGB.g, lobeRGB.b)), 0.0)) * uCon;
	float rcpL = 1.0 / (4.0 * lobe + 1.0);
	gl_FragColor = vec4(clamp((lobe * (b + d + h + f) + e) * rcpL, 0.0, 1.0), 1.0);
}
)";

constexpr const char *BilinearSource = R"(
void main() {
	gl_FragColor = vec4(TEX(vUV).rgb, 1.0);
}
)";

// Sharp bilinear: crisp pixels with anti-aliased edges at non-integer scales.
constexpr const char *SharpPixelsSource = R"(
void main() {
	vec2 texel = vUV * uInSize;
	vec2 scale = max(floor(uOutSize / uInSize + 0.01), vec2(1.0));
	vec2 range = 0.5 - 0.5 / scale;
	vec2 dist = fract(texel) - 0.5;
	vec2 f = (dist - clamp(dist, -range, range)) * scale + 0.5;
	gl_FragColor = vec4(TEX((floor(texel) + f) / uInSize).rgb, 1.0);
}
)";

// Lightweight CRT: scanlines, aperture mask, slight bloom and vignette.
constexpr const char *CrtSource = R"(
void main() {
	vec2 texel = vUV * uInSize;
	vec2 scale = max(uOutSize / uInSize, vec2(1.0));
	vec2 range = 0.5 - 0.5 / scale;
	vec2 dist = fract(texel) - 0.5;
	vec2 f = (dist - clamp(dist, -range, range)) * scale + 0.5;
	vec3 col = TEX((floor(texel) + f) / uInSize).rgb;
	float s = sin(3.14159265 * fract(texel.y));
	float scan = mix(0.62, 1.0, s * s);
	float m = mod(floor(gl_FragCoord.x), 3.0);
	vec3 mask = vec3(0.88);
	if (m < 1.0) mask.r = 1.12; else if (m < 2.0) mask.g = 1.12; else mask.b = 1.12;
	col = col * scan * mask * 1.22;
	vec2 v = vUV - 0.5;
	col *= clamp(1.0 - dot(v, v) * 0.55, 0.0, 1.0);
	gl_FragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
)";

struct Program {
	GLuint id = 0;
	GLint tex = -1;
	GLint inSize = -1;
	GLint outSize = -1;
	GLint con = -1;
	GLint swapRB = -1;
};

Program progEasu, progRcas, progBilinear, progSharpPixels, progCrt;
GLuint fboId = 0;
GLuint fboTex = 0;
int fboW = 0;
int fboH = 0;

GLuint CompileShader(GLenum type, const char *body, bool fragment)
{
	std::string source = isGles ? "#version 100\n" : "#version 110\n";
	if (fragment)
		source += FragmentHeader;
	source += body;
	const char *src = source.c_str();
	const GLuint shader = gl.CreateShader(type);
	gl.ShaderSource(shader, 1, &src, nullptr);
	gl.CompileShader(shader);
	GLint ok = 0;
	gl.GetShaderiv(shader, GL_COMPILE_STATUS, &ok);
	if (ok == 0) {
		char log[1024] = {};
		gl.GetShaderInfoLog(shader, sizeof(log) - 1, nullptr, log);
		LogError("Nephalem: shader compile failed: {}", log);
		gl.DeleteShader(shader);
		return 0;
	}
	return shader;
}

bool BuildProgram(Program &program, const char *fragmentBody)
{
	const GLuint vs = CompileShader(GL_VERTEX_SHADER, VertexSource, false);
	const GLuint fs = CompileShader(GL_FRAGMENT_SHADER, fragmentBody, true);
	if (vs == 0 || fs == 0)
		return false;
	program.id = gl.CreateProgram();
	gl.AttachShader(program.id, vs);
	gl.AttachShader(program.id, fs);
	gl.BindAttribLocation(program.id, 0, "aPos");
	gl.BindAttribLocation(program.id, 1, "aUV");
	gl.LinkProgram(program.id);
	gl.DeleteShader(vs);
	gl.DeleteShader(fs);
	GLint ok = 0;
	gl.GetProgramiv(program.id, GL_LINK_STATUS, &ok);
	if (ok == 0) {
		char log[1024] = {};
		gl.GetProgramInfoLog(program.id, sizeof(log) - 1, nullptr, log);
		LogError("Nephalem: shader link failed: {}", log);
		return false;
	}
	program.tex = gl.GetUniformLocation(program.id, "uTex");
	program.inSize = gl.GetUniformLocation(program.id, "uInSize");
	program.outSize = gl.GetUniformLocation(program.id, "uOutSize");
	program.con = gl.GetUniformLocation(program.id, "uCon");
	program.swapRB = gl.GetUniformLocation(program.id, "uSwapRB");
	return true;
}

bool EnsureResources(SDL_Renderer *renderer)
{
	if (glFailed)
		return false;
	if (glLoaded && activeRenderer == renderer)
		return true;

	SDL_RendererInfo info;
	if (SDL_GetRendererInfo(renderer, &info) != 0 || info.name == nullptr) {
		glFailed = true;
		return false;
	}
	if (std::strcmp(info.name, "opengl") == 0) {
		isGles = false;
	} else if (std::strcmp(info.name, "opengles2") == 0) {
		isGles = true;
	} else {
		Log("Nephalem: upscale filters need an OpenGL renderer, current renderer is {}", info.name);
		glFailed = true;
		return false;
	}

	if (!LoadGl()) {
		glFailed = true;
		return false;
	}
	progEasu = progRcas = progBilinear = progSharpPixels = progCrt = {};
	fboId = fboTex = 0;
	fboW = fboH = 0;
	if (!BuildProgram(progEasu, EasuSource) || !BuildProgram(progRcas, RcasSource) || !BuildProgram(progBilinear, BilinearSource)
	    || !BuildProgram(progSharpPixels, SharpPixelsSource) || !BuildProgram(progCrt, CrtSource)) {
		glFailed = true;
		return false;
	}
	glLoaded = true;
	activeRenderer = renderer;
	Log("Nephalem: GPU upscale filters ready ({})", info.name);
	return true;
}

bool EnsureFbo(int w, int h)
{
	if (fboId != 0 && fboW == w && fboH == h)
		return true;
	if (fboTex != 0)
		gl.DeleteTextures(1, &fboTex);
	if (fboId == 0)
		gl.GenFramebuffers(1, &fboId);
	gl.GenTextures(1, &fboTex);
	gl.BindTexture(GL_TEXTURE_2D, fboTex);
	gl.TexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, nullptr);
	gl.TexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
	gl.TexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
	gl.TexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
	gl.TexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
	gl.BindFramebuffer(GL_FRAMEBUFFER, fboId);
	gl.FramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, fboTex, 0);
	if (gl.CheckFramebufferStatus(GL_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE) {
		LogError("Nephalem: framebuffer incomplete ({}x{})", w, h);
		return false;
	}
	fboW = w;
	fboH = h;
	return true;
}

struct SavedState {
	GLint program;
	GLint activeTexture;
	GLint texture0;
	GLint framebuffer;
	GLint viewport[4];
	GLboolean blend;
	GLboolean scissor;
	GLint arrayBuffer;
	struct Attrib {
		GLint enabled, size, stride, type, normalized, buffer;
		void *pointer;
	} attribs[2];
};

void SaveState(SavedState &s)
{
	gl.GetIntegerv(GL_CURRENT_PROGRAM, &s.program);
	gl.GetIntegerv(GL_ACTIVE_TEXTURE, &s.activeTexture);
	gl.ActiveTexture(GL_TEXTURE0);
	gl.GetIntegerv(GL_TEXTURE_BINDING_2D, &s.texture0);
	gl.GetIntegerv(GL_FRAMEBUFFER_BINDING, &s.framebuffer);
	gl.GetIntegerv(GL_VIEWPORT, s.viewport);
	s.blend = gl.IsEnabled(GL_BLEND);
	s.scissor = gl.IsEnabled(GL_SCISSOR_TEST);
	gl.GetIntegerv(GL_ARRAY_BUFFER_BINDING, &s.arrayBuffer);
	for (GLuint i = 0; i < 2; i++) {
		auto &a = s.attribs[i];
		gl.GetVertexAttribiv(i, GL_VERTEX_ATTRIB_ARRAY_ENABLED, &a.enabled);
		gl.GetVertexAttribiv(i, GL_VERTEX_ATTRIB_ARRAY_SIZE, &a.size);
		gl.GetVertexAttribiv(i, GL_VERTEX_ATTRIB_ARRAY_STRIDE, &a.stride);
		gl.GetVertexAttribiv(i, GL_VERTEX_ATTRIB_ARRAY_TYPE, &a.type);
		gl.GetVertexAttribiv(i, GL_VERTEX_ATTRIB_ARRAY_NORMALIZED, &a.normalized);
		gl.GetVertexAttribiv(i, GL_VERTEX_ATTRIB_ARRAY_BUFFER_BINDING, &a.buffer);
		a.pointer = nullptr;
		gl.GetVertexAttribPointerv(i, GL_VERTEX_ATTRIB_ARRAY_POINTER, &a.pointer);
	}
}

void RestoreState(const SavedState &s)
{
	for (GLuint i = 0; i < 2; i++) {
		const auto &a = s.attribs[i];
		gl.BindBuffer(GL_ARRAY_BUFFER, static_cast<GLuint>(a.buffer));
		if (a.size > 0)
			gl.VertexAttribPointer(i, a.size, static_cast<GLenum>(a.type), static_cast<GLboolean>(a.normalized), a.stride, a.pointer);
		if (a.enabled != 0)
			gl.EnableVertexAttribArray(i);
		else
			gl.DisableVertexAttribArray(i);
	}
	gl.BindBuffer(GL_ARRAY_BUFFER, static_cast<GLuint>(s.arrayBuffer));
	if (s.scissor != 0)
		gl.Enable(GL_SCISSOR_TEST);
	if (s.blend != 0)
		gl.Enable(GL_BLEND);
	gl.Viewport(s.viewport[0], s.viewport[1], s.viewport[2], s.viewport[3]);
	gl.BindFramebuffer(GL_FRAMEBUFFER, static_cast<GLuint>(s.framebuffer));
	gl.ActiveTexture(GL_TEXTURE0);
	gl.BindTexture(GL_TEXTURE_2D, static_cast<GLuint>(s.texture0));
	gl.ActiveTexture(static_cast<GLenum>(s.activeTexture));
	gl.UseProgram(static_cast<GLuint>(s.program));
}

// Source-space UVs (v = 0 is the top row of the game frame) and upright UVs for FBO sampling.
constexpr GLfloat QuadPos[] = { -1.F, -1.F, 1.F, -1.F, -1.F, 1.F, 1.F, 1.F };
constexpr GLfloat QuadUvSource[] = { 0.F, 1.F, 1.F, 1.F, 0.F, 0.F, 1.F, 0.F };
constexpr GLfloat QuadUvUpright[] = { 0.F, 0.F, 1.F, 0.F, 0.F, 1.F, 1.F, 1.F };

void DrawPass(const Program &program, const GLfloat *uvs, float inW, float inH, float outW, float outH, float con, bool swapRB = false)
{
	gl.UseProgram(program.id);
	if (program.tex >= 0)
		gl.Uniform1i(program.tex, 0);
	if (program.inSize >= 0)
		gl.Uniform2f(program.inSize, inW, inH);
	if (program.outSize >= 0)
		gl.Uniform2f(program.outSize, outW, outH);
	if (program.con >= 0)
		gl.Uniform1f(program.con, con);
	if (program.swapRB >= 0)
		gl.Uniform1f(program.swapRB, swapRB ? 1.F : 0.F);
	gl.VertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 0, QuadPos);
	gl.VertexAttribPointer(1, 2, GL_FLOAT, GL_FALSE, 0, uvs);
	gl.EnableVertexAttribArray(0);
	gl.EnableVertexAttribArray(1);
	gl.DrawArrays(GL_TRIANGLE_STRIP, 0, 4);
}

} // namespace

void PrepareRendererHints()
{
#if !defined(__ANDROID__) && !defined(__EMSCRIPTEN__)
	const char *current = SDL_GetHint(SDL_HINT_RENDER_DRIVER);
	if (current == nullptr || current[0] == '\0')
		SDL_SetHint(SDL_HINT_RENDER_DRIVER, "opengl");
#endif
	glLoaded = false;
	glFailed = false;
	activeRenderer = nullptr;
}

bool PresentWithUpscaleFilter(SDL_Renderer *renderer, SDL_Texture *texture)
{
	const UpscaleFilter filter = *GetOptions().Graphics.upscaleFilter;
	if (filter == UpscaleFilter::Off || renderer == nullptr || texture == nullptr)
		return false;

	int outW = 0;
	int outH = 0;
	if (SDL_GetRendererOutputSize(renderer, &outW, &outH) != 0 || outW <= 0 || outH <= 0)
		return false;
	const int inW = gnScreenWidth;
	const int inH = gnScreenHeight;

	// Same letterboxing as SDL_RenderSetLogicalSize.
	float scale = std::min(static_cast<float>(outW) / inW, static_cast<float>(outH) / inH);
	if (*GetOptions().Graphics.integerScaling)
		scale = std::max(1.F, std::floor(scale));
	const int dstW = static_cast<int>(std::floor(inW * scale));
	const int dstH = static_cast<int>(std::floor(inH * scale));
	if (dstW <= inW && dstH <= inH)
		return false; // not upscaling: nothing to do
	const int dstX = (outW - dstW) / 2;
	const int dstY = outH - (outH - dstH) / 2 - dstH; // GL origin is bottom-left

	if (SDL_RenderFlush(renderer) != 0)
		return false;
	if (!EnsureResources(renderer))
		return false;

	SavedState saved {};
	SaveState(saved);

	float texW = 0;
	float texH = 0;
	if (SDL_GL_BindTexture(texture, &texW, &texH) != 0 || texW > 1.01F || texH > 1.01F) {
		// Rectangle textures (non-normalized coordinates) are not supported.
		SDL_GL_UnbindTexture(texture);
		RestoreState(saved);
		glFailed = true;
		return false;
	}
	// Red/blue swizzle needed when sampling an ARGB texture of the GLES2 renderer directly.
	Uint32 texFormat = 0;
	SDL_QueryTexture(texture, &texFormat, nullptr, nullptr, nullptr);
	const bool swapRB = isGles && (texFormat == SDL_PIXELFORMAT_ARGB8888 || texFormat == SDL_PIXELFORMAT_RGB888);

	GLint srcTex = 0;
	gl.GetIntegerv(GL_TEXTURE_BINDING_2D, &srcTex);
	GLint oldMin = 0;
	GLint oldMag = 0;
	gl.GetTexParameteriv(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, &oldMin);
	gl.GetTexParameteriv(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, &oldMag);
	gl.TexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
	gl.TexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);

	gl.Disable(GL_BLEND);
	gl.Disable(GL_SCISSOR_TEST);
	gl.BindBuffer(GL_ARRAY_BUFFER, 0);

	const float sharpness = std::clamp(*GetOptions().Graphics.upscaleSharpness, 0, 20) / 10.F;
	const float con = std::exp2(-sharpness);
	const auto screenFbo = static_cast<GLuint>(saved.framebuffer);
	bool ok = true;

	if (filter == UpscaleFilter::Fsr || filter == UpscaleFilter::Sharpen) {
		// Pass 1: EASU (or bilinear) into an output-sized framebuffer.
		ok = EnsureFbo(dstW, dstH);
		if (ok) {
			gl.BindFramebuffer(GL_FRAMEBUFFER, fboId);
			gl.Viewport(0, 0, dstW, dstH);
			gl.ActiveTexture(GL_TEXTURE0);
			gl.BindTexture(GL_TEXTURE_2D, static_cast<GLuint>(srcTex));
			DrawPass(filter == UpscaleFilter::Fsr ? progEasu : progBilinear, QuadUvSource, static_cast<float>(inW), static_cast<float>(inH), static_cast<float>(dstW), static_cast<float>(dstH), con, swapRB);
			// Pass 2: RCAS to the screen.
			gl.BindFramebuffer(GL_FRAMEBUFFER, screenFbo);
			gl.Viewport(dstX, dstY, dstW, dstH);
			gl.BindTexture(GL_TEXTURE_2D, fboTex);
			DrawPass(progRcas, QuadUvUpright, static_cast<float>(dstW), static_cast<float>(dstH), static_cast<float>(dstW), static_cast<float>(dstH), con);
		}
	} else {
		gl.BindFramebuffer(GL_FRAMEBUFFER, screenFbo);
		gl.Viewport(dstX, dstY, dstW, dstH);
		gl.ActiveTexture(GL_TEXTURE0);
		gl.BindTexture(GL_TEXTURE_2D, static_cast<GLuint>(srcTex));
		DrawPass(filter == UpscaleFilter::Crt ? progCrt : progSharpPixels, QuadUvSource, static_cast<float>(inW), static_cast<float>(inH), static_cast<float>(dstW), static_cast<float>(dstH), con, swapRB);
	}

	// Restore the SDL texture's sampling state.
	gl.ActiveTexture(GL_TEXTURE0);
	gl.BindTexture(GL_TEXTURE_2D, static_cast<GLuint>(srcTex));
	gl.TexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, oldMin);
	gl.TexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, oldMag);
	SDL_GL_UnbindTexture(texture);
	RestoreState(saved);

	if (!ok) {
		glFailed = true;
		return false;
	}
	return true;
}

#endif // NEPHALEM_GL_FILTERS

} // namespace nephalem
} // namespace devilution
