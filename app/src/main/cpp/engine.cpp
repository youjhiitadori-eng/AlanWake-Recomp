#include "engine.h"
#include <android/log.h>
namespace aw {
bool Engine::attach(ANativeWindow* window) {
 detach();
 renderer = createGles();
 if (!renderer || !renderer->init(window)) { detach(); return false; }
 active = true; frames = 0;
 start = last = std::chrono::steady_clock::now();
 return true;
}
void Engine::detach() {
 active = false;
 if (renderer) { renderer->shutdown(); delete renderer; renderer = nullptr; }
}
bool Engine::tick() {
 if (!active) return false;
 auto now = std::chrono::steady_clock::now();
 float elapsed = std::chrono::duration<float>(now-start).count();
 if (!renderer->frame(elapsed)) { detach(); return false; }
 ++frames;
 float interval = std::chrono::duration<float>(now-last).count();
 if (interval >= 2.f) {
  __android_log_print(ANDROID_LOG_INFO,"AWRecomp","OpenGL ES FPS: %.1f",frames/interval);
  frames=0; last=now;
 }
 return true;
}
}
