#pragma once
#include <cstddef>
#include <cstdint>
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
}
