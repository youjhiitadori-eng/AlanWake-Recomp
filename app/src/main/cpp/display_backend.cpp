#include "display_backend.h"
#include "frame_renderer.h"
#include <EGL/egl.h>
#include <GLES2/gl2.h>
#include <cstring>
#include <algorithm>
#include <limits>
#include <vector>
namespace wake {
namespace { struct Cache { ANativeWindow* w=nullptr; EGLDisplay d=EGL_NO_DISPLAY; EGLContext c=EGL_NO_CONTEXT; EGLSurface s=EGL_NO_SURFACE; GLuint vs=0,fs=0,program=0,tex=0; int tw=0,th=0; bool initialized=false; void reset(){if(d!=EGL_NO_DISPLAY&&initialized){if(c!=EGL_NO_CONTEXT&&s!=EGL_NO_SURFACE&&eglMakeCurrent(d,s,s,c)){if(tex)glDeleteTextures(1,&tex);if(program)glDeleteProgram(program);if(vs)glDeleteShader(vs);if(fs)glDeleteShader(fs);}eglMakeCurrent(d,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT);if(s!=EGL_NO_SURFACE)eglDestroySurface(d,s);if(c!=EGL_NO_CONTEXT)eglDestroyContext(d,c);eglTerminate(d);}if(w)ANativeWindow_release(w);w=nullptr;d=EGL_NO_DISPLAY;c=EGL_NO_CONTEXT;s=EGL_NO_SURFACE;vs=fs=program=tex=0;tw=th=0;initialized=false;} ~Cache(){reset();}}; thread_local Cache cache; }
DisplayBackend::~DisplayBackend(){detach();}
bool DisplayBackend::attach(ANativeWindow* w,int width,int height){
 if(!w||width<1||height<1){if(w)ANativeWindow_release(w);return false;}
 if(ANativeWindow_setBuffersGeometry(w,width,height,WINDOW_FORMAT_RGBA_8888)!=0){ANativeWindow_release(w);return false;}
 detach();window_=w;return true;
}
bool DisplayBackend::presentRgba(const uint8_t* pixels,size_t size,int width,int height,size_t rowBytes){
 if(!window_||!pixels||width<1||height<1||width>4096||height>4096||size_t(width)*height>kFrameMaxPixels)return false;
 size_t row=size_t(width)*4;
 if(rowBytes<row||rowBytes>std::numeric_limits<size_t>::max()/size_t(height))return false;
 size_t last=rowBytes*size_t(height-1);
 if(last>size||row>size-last)return false;
 if(cache.w && cache.w!=window_)cache.reset(); bool fresh=!cache.w;
 EGLDisplay d=cache.d; EGLContext c=cache.c; EGLSurface s=cache.s; GLuint vs=cache.vs,fs=cache.fs,program=cache.program,tex=cache.tex;
 bool ok=true; if(fresh){cache.w=window_;ANativeWindow_acquire(cache.w);d=eglGetDisplay(EGL_DEFAULT_DISPLAY);ok=d!=EGL_NO_DISPLAY&&eglInitialize(d,nullptr,nullptr);cache.d=d;cache.initialized=ok;
 EGLConfig cfg=nullptr;EGLint n=0;
 EGLint attrs[]={EGL_SURFACE_TYPE,EGL_WINDOW_BIT,EGL_RENDERABLE_TYPE,EGL_OPENGL_ES2_BIT,EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_NONE};
 if(ok)ok=eglChooseConfig(d,attrs,&cfg,1,&n)&&n>0&&eglBindAPI(EGL_OPENGL_ES_API);
 EGLint ca[]={EGL_CONTEXT_CLIENT_VERSION,2,EGL_NONE};
 if(ok){c=eglCreateContext(d,cfg,EGL_NO_CONTEXT,ca);ok=c!=EGL_NO_CONTEXT;}
 if(ok){s=eglCreateWindowSurface(d,cfg,window_,nullptr);ok=s!=EGL_NO_SURFACE;}
 if(ok)ok=eglMakeCurrent(d,s,s,c);
 const char* v="attribute vec2 p; attribute vec2 uv; varying vec2 t; void main(){t=uv;gl_Position=vec4(p,0.,1.);}";
 const char* f="precision mediump float; varying vec2 t; uniform sampler2D image; void main(){gl_FragColor=texture2D(image,t);}";
 auto compile=[](GLenum type,const char* src){GLuint sh=glCreateShader(type);if(!sh)return GLuint(0);glShaderSource(sh,1,&src,nullptr);glCompileShader(sh);GLint good=0;glGetShaderiv(sh,GL_COMPILE_STATUS,&good);if(!good){glDeleteShader(sh);return GLuint(0);}return sh;};
 if(ok){GLint maxTexture=0;glGetIntegerv(GL_MAX_TEXTURE_SIZE,&maxTexture);ok=maxTexture>0&&width<=maxTexture&&height<=maxTexture;}
 if(ok){vs=compile(GL_VERTEX_SHADER,v);fs=compile(GL_FRAGMENT_SHADER,f);ok=vs&&fs;}
 if(ok){program=glCreateProgram();if(program){glAttachShader(program,vs);glAttachShader(program,fs);glBindAttribLocation(program,0,"p");glBindAttribLocation(program,1,"uv");glLinkProgram(program);GLint good=0;glGetProgramiv(program,GL_LINK_STATUS,&good);ok=good;}else ok=false;}
 cache.d=d;cache.c=c;cache.s=s;cache.vs=vs;cache.fs=fs;cache.program=program; if(!ok){cache.reset();return false;} } else ok=eglMakeCurrent(d,s,s,c);
 std::vector<uint8_t> packed;
 const uint8_t* src=pixels;
 if(ok&&rowBytes!=row){try{packed.resize(row*size_t(height));for(int y=0;y<height;++y)std::memcpy(packed.data()+size_t(y)*row,pixels+size_t(y)*rowBytes,row);src=packed.data();}catch(...){ok=false;}}
 if(ok){EGLint sw=0,sh=0;ok=eglQuerySurface(d,s,EGL_WIDTH,&sw)&&eglQuerySurface(d,s,EGL_HEIGHT,&sh)&&sw>0&&sh>0;
 if(ok){const GLfloat verts[]={-1,-1,0,1, 1,-1,1,1, -1,1,0,0, 1,1,1,0};
 glViewport(0,0,sw,sh);glDisable(GL_SCISSOR_TEST);glClearColor(0.f,0.f,0.f,1.f);glClear(GL_COLOR_BUFFER_BIT);const float scale=std::min(float(sw)/width,float(sh)/height);const int vw=std::max(1,int(width*scale));const int vh=std::max(1,int(height*scale));glViewport((sw-vw)/2,(sh-vh)/2,vw,vh);glUseProgram(program);if(!tex){glGenTextures(1,&tex);cache.tex=tex;}glActiveTexture(GL_TEXTURE0);glBindTexture(GL_TEXTURE_2D,tex);
 glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);glPixelStorei(GL_UNPACK_ALIGNMENT,1);
 if(cache.tw!=width||cache.th!=height){GLint maxTexture=0;glGetIntegerv(GL_MAX_TEXTURE_SIZE,&maxTexture);if(maxTexture<=0||width>maxTexture||height>maxTexture){cache.reset();return false;}glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA,width,height,0,GL_RGBA,GL_UNSIGNED_BYTE,nullptr);if(glGetError()!=GL_NO_ERROR){cache.reset();return false;}cache.tw=width;cache.th=height;} glTexSubImage2D(GL_TEXTURE_2D,0,0,0,width,height,GL_RGBA,GL_UNSIGNED_BYTE,src);
 glUniform1i(glGetUniformLocation(program,"image"),0);glEnableVertexAttribArray(0);glEnableVertexAttribArray(1);glVertexAttribPointer(0,2,GL_FLOAT,GL_FALSE,4*sizeof(GLfloat),verts);glVertexAttribPointer(1,2,GL_FLOAT,GL_FALSE,4*sizeof(GLfloat),verts+2);glDrawArrays(GL_TRIANGLE_STRIP,0,4);
 ok=tex&&glGetError()==GL_NO_ERROR&&eglSwapBuffers(d,s);}}
 if(!ok){const EGLint error=eglGetError();if(error==EGL_CONTEXT_LOST||error==EGL_BAD_SURFACE||error==EGL_BAD_NATIVE_WINDOW||error==EGL_BAD_DISPLAY||error==EGL_NOT_INITIALIZED||error==EGL_BAD_CONTEXT)cache.reset();}return ok;
}
void DisplayBackend::detach(){if(cache.w==window_)cache.reset();if(window_){ANativeWindow_release(window_);window_=nullptr;}}
}
