#pragma once
#include "frame_mailbox.h"
#include "display_backend.h"
#include <thread>
#include <future>
#include <memory>
#include <chrono>
#include <mutex>

namespace wake {
// Lifecycle methods are called by one owner thread. Window is borrowed at start.
// Readiness confirms native-window attachment only; EGL is initialized on first frame.
// A session is single-use; create another instance after surface recreation.
class FrameRenderer {
    FrameMailbox mailbox_;
    std::thread worker_;
    bool started_ = false;
public:
    FrameRenderer() = default;
    FrameRenderer(const FrameRenderer&) = delete;
    FrameRenderer& operator=(const FrameRenderer&) = delete;
    ~FrameRenderer() { stop(); }

    bool start(ANativeWindow* window, int width, int height) {
        if (started_ || !window || width < 1 || height < 1) return false;
        auto ready = std::make_shared<std::promise<bool>>();
        auto result = ready->get_future();
        ANativeWindow_acquire(window);
        try {
            worker_ = std::thread([this, window, width, height, ready] {
                DisplayBackend backend;
                // attach consumes the acquired reference even on failure.
                bool attached = false;
                try {
                    attached = backend.attach(window, width, height);
                } catch (...) {
                    attached = false;
                }
                try {
                    ready->set_value(attached);
                } catch (...) {
                    // The owner may already have abandoned the startup handshake.
                }
                if (!attached) {
                    mailbox_.close();
                    return;
                }
                try {
                    FramePacket frame{};
                    while (mailbox_.take(frame)) {
                        if (!backend.presentFrame(frame)) {
                            mailbox_.close();
                            break;
                        }
                    }
                } catch (...) {
                    // Never let a rendering/queue exception terminate the process.
                    mailbox_.close();
                }
                // EGL cache and native window are released on this same thread.
                try { backend.detach(); } catch (...) {}
            });
        } catch (...) {
            ANativeWindow_release(window);
            return false;
        }
        started_ = true;
        // A timeout closes ingress but leaves ownership with this session until stop/join.
        // This handshake does not claim EGL/GLES is ready: that is lazy in presentRgba().
        if (result.wait_for(std::chrono::seconds(5)) != std::future_status::ready || !result.get()) {
            mailbox_.close();
            return false;
        }
        return true;
    }
    bool submit(FramePacket frame) { return mailbox_.publish(std::move(frame)); }
    void stop() {
        mailbox_.close();
        if (worker_.joinable()) worker_.join();
    }
};
// One ingress per transport connection, called by its single reader thread.
// Renderer must outlive ingress. Reset/discard ingress after EOF or protocol error.
class FrameIngress {
    FrameStreamDecoder decoder_;
    FrameRenderer& renderer_;
    mutable std::mutex mutex_;
public:
    explicit FrameIngress(FrameRenderer& renderer) : renderer_(renderer) {}
    FrameStreamResult feed(const uint8_t* bytes, size_t size) {
        std::lock_guard<std::mutex> lock(mutex_);
        return decoder_.feed(bytes, size, [this](FramePacket frame) {
            return renderer_.submit(std::move(frame));
        });
    }
    void reset() {
        std::lock_guard<std::mutex> lock(mutex_);
        decoder_.reset();
    }
    bool incomplete() const {
        std::lock_guard<std::mutex> lock(mutex_);
        return decoder_.incomplete();
    }
};

}
