#include "engine.h"
#include <android/native_window.h>
#include <android/log.h>
#include <EGL/egl.h>
#include <GLES3/gl3.h>
#include <cmath>
namespace aw {
class Gles final : public Renderer {
 EGLDisplay d=EGL_NO_DISPLAY; EGLContext c=EGL_NO_CONTEXT; EGLSurface s=EGL_NO_SURFACE;
 GLuint program=0, vao=0; GLint angle=-1;
 GLuint shader(GLenum type,const char* src) {
  GLuint sh=glCreateShader(type); glShaderSource(sh,1,&src,nullptr); glCompileShader(sh);
  GLint ok=0; glGetShaderiv(sh,GL_COMPILE_STATUS,&ok);
  if(!ok){ char log[1024]{}; glGetShaderInfoLog(sh,sizeof(log),nullptr,log); __android_log_print(ANDROID_LOG_ERROR,"AWRecomp","Shader: %s",log); glDeleteShader(sh); return 0; }
  return sh;
 }
public:
 bool init(ANativeWindow* w) override {
  d=eglGetDisplay(EGL_DEFAULT_DISPLAY);
  if(d==EGL_NO_DISPLAY || !eglInitialize(d,nullptr,nullptr) || !eglBindAPI(EGL_OPENGL_ES_API)) return false;
  EGLint attrs[]={EGL_SURFACE_TYPE,EGL_WINDOW_BIT,EGL_RENDERABLE_TYPE,EGL_OPENGL_ES3_BIT,EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_NONE};
  EGLConfig cfg; EGLint count=0;
  if(!eglChooseConfig(d,attrs,&cfg,1,&count)||count<1) return false;
  EGLint format=0; eglGetConfigAttrib(d,cfg,EGL_NATIVE_VISUAL_ID,&format);
  ANativeWindow_setBuffersGeometry(w,0,0,format);
  EGLint ctx[]={EGL_CONTEXT_CLIENT_VERSION,3,EGL_NONE};
  c=eglCreateContext(d,cfg,EGL_NO_CONTEXT,ctx); s=eglCreateWindowSurface(d,cfg,w,nullptr);
  if(c==EGL_NO_CONTEXT||s==EGL_NO_SURFACE||!eglMakeCurrent(d,s,s,c)) return false;
  const char* vs=R"(#version 300 es
  uniform float angle;
  const vec2 p[3]=vec2[3](vec2(0.,0.65),vec2(-0.65,-0.5),vec2(0.65,-0.5));
  void main(){float a=angle; mat2 r=mat2(cos(a),-sin(a),sin(a),cos(a)); gl_Position=vec4(r*p[gl_VertexID],0.,1.);})";
  const char* fs=R"(#version 300 es
  precision mediump float;
  out vec4 color;
  void main(){color=vec4(0.95,0.72,0.35,1.);})";
  GLuint v=shader(GL_VERTEX_SHADER,vs), f=shader(GL_FRAGMENT_SHADER,fs);
  if(!v||!f){if(v)glDeleteShader(v); if(f)glDeleteShader(f); return false;}
  program=glCreateProgram(); glAttachShader(program,v); glAttachShader(program,f); glLinkProgram(program);
  glDeleteShader(v); glDeleteShader(f);
  GLint ok=0; glGetProgramiv(program,GL_LINK_STATUS,&ok); if(!ok)return false;
  angle=glGetUniformLocation(program,"angle"); glGenVertexArrays(1,&vao);
  eglSwapInterval(d,1);
  __android_log_print(ANDROID_LOG_INFO,"AWRecomp","Renderer: %s",glGetString(GL_RENDERER));
  return true;
 }
 bool frame(float t) override {
  EGLint w=0,h=0; if(!eglQuerySurface(d,s,EGL_WIDTH,&w)||!eglQuerySurface(d,s,EGL_HEIGHT,&h)||w<=0||h<=0)return false;
  glViewport(0,0,w,h); glClearColor(0.025f,0.035f,0.06f,1.f); glClear(GL_COLOR_BUFFER_BIT);
  glUseProgram(program); glUniform1f(angle,t); glBindVertexArray(vao); glDrawArrays(GL_TRIANGLES,0,3);
  return eglSwapBuffers(d,s)==EGL_TRUE;
 }
 void shutdown() override {
  if(d!=EGL_NO_DISPLAY && c!=EGL_NO_CONTEXT && s!=EGL_NO_SURFACE) eglMakeCurrent(d,s,s,c);
  if(program)glDeleteProgram(program); if(vao)glDeleteVertexArrays(1,&vao);
  program=vao=0;
  if(d!=EGL_NO_DISPLAY){eglMakeCurrent(d,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT); if(s!=EGL_NO_SURFACE)eglDestroySurface(d,s); if(c!=EGL_NO_CONTEXT)eglDestroyContext(d,c); eglTerminate(d);}
  d=EGL_NO_DISPLAY;c=EGL_NO_CONTEXT;s=EGL_NO_SURFACE;
 }
};
Renderer* createGles(){return new Gles();}
}
