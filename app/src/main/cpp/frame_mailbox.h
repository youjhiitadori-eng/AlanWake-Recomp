#pragma once
#include "frame_packet.h"
#include <condition_variable>
#include <mutex>
#include <optional>
#include <utility>

namespace wake {
// Single consumer. Producers may publish concurrently; stale frames are replaced.
class FrameMailbox {
    std::mutex mutex_;
    std::condition_variable ready_;
    std::optional<FramePacket> pending_;
    bool closed_ = false;
public:
    bool publish(FramePacket frame) {
        if (!frame.width || !frame.height || frame.width > 4096 ||
            frame.height > 4096 || size_t(frame.width)*frame.height > kFrameMaxPixels ||
            frame.rgba.size() != size_t(frame.width)*frame.height*4) return false;
        {
            std::lock_guard<std::mutex> lock(mutex_);
            if (closed_) return false;
            pending_.emplace(std::move(frame));
        }
        ready_.notify_one();
        return true;
    }
    bool take(FramePacket& frame) {
        std::unique_lock<std::mutex> lock(mutex_);
        ready_.wait(lock,[this]{return closed_ || pending_.has_value();});
        if (closed_) return false;
        frame=std::move(*pending_);
        pending_.reset();
        return true;
    }
    void close() {
        {
            std::lock_guard<std::mutex> lock(mutex_);
            closed_=true;
            pending_.reset();
        }
        ready_.notify_all();
    }
};
}
