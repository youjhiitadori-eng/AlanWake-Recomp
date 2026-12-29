#pragma once
#include <cstddef>
#include <cstdint>
#include <algorithm>
#include <cstring>
#include <new>
#include <utility>
#include <vector>

namespace wake {
struct FramePacket {
    uint32_t width, height;
    std::vector<uint8_t> rgba;
};
struct FrameHeader {
    uint32_t width, height, stride, payloadBytes;
};
inline constexpr size_t kFrameHeaderBytes = 24;
inline constexpr size_t kFrameMaxPixels = 8u * 1024u * 1024u;
// WDRG, version 1, width, height, stride, payload; little-endian RGBA8.
inline uint32_t frameU32(const uint8_t* p) {
    return uint32_t(p[0]) | (uint32_t(p[1]) << 8) |
           (uint32_t(p[2]) << 16) | (uint32_t(p[3]) << 24);
}
// Validate before allocating or reading payload from a stream.
// Output remains unchanged on failure.
inline bool decodeFrameHeader(const uint8_t* p, size_t n, FrameHeader& out) {
    if (!p || n < kFrameHeaderBytes || p[0]!='W' || p[1]!='D' ||
        p[2]!='R' || p[3]!='G' || frameU32(p+4)!=1) return false;
    const uint32_t w=frameU32(p+8), h=frameU32(p+12);
    const uint32_t stride=frameU32(p+16), bytes=frameU32(p+20);
    if (!w || !h || w>4096 || h>4096 || size_t(w)*h>kFrameMaxPixels ||
        stride!=size_t(w)*4 || bytes!=size_t(stride)*h) return false;
    out=FrameHeader{w,h,stride,bytes};
    return true;
}
inline bool decodeFrame(const uint8_t* p, size_t n, FramePacket& out) {
    FrameHeader header{};
    if (!decodeFrameHeader(p,n,header) ||
        n-kFrameHeaderBytes!=header.payloadBytes) return false;
    FramePacket next{header.width,header.height,{}};
    next.rgba.assign(p+kFrameHeaderBytes,p+n);
    out=std::move(next);
    return true;
}
// Incremental single-stream decoder. One instance must have one producer.
// A malformed header poisons the stream; reset only for a new connection.
enum class FrameStreamResult { ok, invalid_header, no_memory, stopped };
class FrameStreamDecoder {
    uint8_t header_[kFrameHeaderBytes]{};
    size_t headerUsed_ = 0, payloadUsed_ = 0;
    FrameHeader current_{};
    FramePacket packet_{};
    FrameStreamResult state_ = FrameStreamResult::ok;
public:
    void reset() {
        headerUsed_ = payloadUsed_ = 0;
        current_ = FrameHeader{};
        packet_ = FramePacket{};
        state_ = FrameStreamResult::ok;
    }
    bool incomplete() const { return headerUsed_ != 0 || payloadUsed_ != 0; }
    // Sink receives ownership of the completed frame. False stops the stream.
    // Callers must reset after EOF/error and before accepting another connection.
    template<class Sink>
    FrameStreamResult feed(const uint8_t* data, size_t size, Sink&& sink) {
        if (state_ != FrameStreamResult::ok) return state_;
        if (!data && size) return state_ = FrameStreamResult::invalid_header;
        while (size) {
            if (headerUsed_ < kFrameHeaderBytes) {
                const size_t count = std::min(size, kFrameHeaderBytes-headerUsed_);
                std::memcpy(header_+headerUsed_,data,count);
                headerUsed_ += count; data += count; size -= count;
                if (headerUsed_ != kFrameHeaderBytes) continue;
                if (!decodeFrameHeader(header_,headerUsed_,current_))
                    return state_ = FrameStreamResult::invalid_header;
                packet_.width = current_.width;
                packet_.height = current_.height;
                try {
                    packet_.rgba.resize(current_.payloadBytes);
                } catch (const std::bad_alloc&) {
                    return state_ = FrameStreamResult::no_memory;
                }
            }
            const size_t count = std::min(size, size_t(current_.payloadBytes)-payloadUsed_);
            std::memcpy(packet_.rgba.data()+payloadUsed_,data,count);
            payloadUsed_ += count; data += count; size -= count;
            if (payloadUsed_ == current_.payloadBytes) {
                headerUsed_ = payloadUsed_ = 0;
                current_ = FrameHeader{};
                if (!sink(std::move(packet_)))
                    return state_ = FrameStreamResult::stopped;
            }
        }
        return state_;
    }
};

}
