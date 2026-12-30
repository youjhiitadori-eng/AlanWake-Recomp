#pragma once
#include "frame_renderer.h"
#include <array>
#include <cerrno>
#include <new>
#include <unistd.h>

namespace wake {
enum class StreamEnd { eof, truncated, invalid, stopped, io_error };
// Caller owns fd and must ensure blocking reads can be interrupted during shutdown.
// Use on a dedicated transport thread, never the Android UI thread.
inline StreamEnd readFrameStream(int fd, FrameIngress& ingress) {
    std::array<uint8_t, 16384> buffer{};
    for (;;) {
        ssize_t n=::read(fd,buffer.data(),buffer.size());
        if(n==0) return ingress.incomplete()?StreamEnd::truncated:StreamEnd::eof;
        if(n<0) {
            if(errno==EINTR) continue;
            return StreamEnd::io_error;
        }
        FrameStreamResult result;
        try {
            result = ingress.feed(buffer.data(), static_cast<size_t>(n));
        } catch (const std::bad_alloc&) {
            return StreamEnd::io_error;
        } catch (...) {
            return StreamEnd::invalid;
        }
        switch(result) {
            case FrameStreamResult::ok: break;
            case FrameStreamResult::stopped: return StreamEnd::stopped;
            default: return StreamEnd::invalid;
        }
    }
}
}
