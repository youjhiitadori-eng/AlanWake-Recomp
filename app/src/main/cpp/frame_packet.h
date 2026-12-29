#pragma once
#include <cstddef>
#include <cstdint>
#include <vector>

namespace wake {
struct FramePacket {
    uint32_t width, height;
    std::vector<uint8_t> rgba;
};
// 24-byte header: magic WDRG, version 1, width, height, stride, payload.
// All integers little-endian. Payload is tightly packed RGBA8.
inline uint32_t frameU32(const uint8_t* p) {
    return uint32_t(p[0]) | (uint32_t(p[1]) << 8) |
           (uint32_t(p[2]) << 16) | (uint32_t(p[3]) << 24);
}
inline bool decodeFrame(const uint8_t* p, size_t n, FramePacket& out) {
    constexpr size_t header = 24, maxPixels = 8u * 1024u * 1024u;
    if (!p || n < header || p[0]!='W' || p[1]!='D' || p[2]!='R' || p[3]!='G' ||
        frameU32(p+4)!=1) return false;
    const uint32_t w=frameU32(p+8), h=frameU32(p+12);
    const uint32_t stride=frameU32(p+16), bytes=frameU32(p+20);
    if (!w || !h || w>4096 || h>4096 || size_t(w)*h>maxPixels ||
        stride!=size_t(w)*4 || bytes!=size_t(stride)*h ||
        n-header!=bytes) return false;
    FramePacket next{w,h,{}};
    next.rgba.assign(p+header,p+n);
    out=std::move(next);
    return true;
}
}
