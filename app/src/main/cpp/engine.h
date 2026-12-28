#pragma once
#include <chrono>
struct ANativeWindow;
namespace aw {
class Renderer {
public:
 virtual ~Renderer() = default;
 virtual bool init(ANativeWindow*) = 0;
 virtual bool frame(float time) = 0;
 virtual void shutdown() = 0;
};
class Engine {
public:
 bool attach(ANativeWindow*);
 void detach();
 bool tick();
 bool ready() const { return active; }
private:
 Renderer* renderer = nullptr;
 bool active = false;
 unsigned frames = 0;
 std::chrono::steady_clock::time_point start, last;
};
Renderer* createGles();
}
