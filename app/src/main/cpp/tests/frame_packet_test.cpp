#include "../frame_packet.h"
#include <cassert>
#include <cstdint>
#include <vector>
static void put(std::vector<uint8_t>& b,size_t i,uint32_t v) {
    for(unsigned j=0;j<4;j++) b[i+j]=uint8_t(v>>(j*8));
}
int main() {
    std::vector<uint8_t> b(32,0);
    b[0]='W'; b[1]='D'; b[2]='R'; b[3]='G';
    put(b,4,1); put(b,8,2); put(b,12,1); put(b,16,8); put(b,20,8);
    b[24]=42;
    wake::FramePacket out{};
    assert(wake::decodeFrame(b.data(),b.size(),out));
    assert(out.width==2 && out.height==1 && out.rgba[0]==42);
    for(size_t i=0;i<24;i++) assert(!wake::decodeFrame(b.data(),i,out));
    b[0]=0; assert(!wake::decodeFrame(b.data(),b.size(),out)); b[0]='W';
    put(b,4,2); assert(!wake::decodeFrame(b.data(),b.size(),out)); put(b,4,1);
    put(b,8,0xffffffffu); assert(!wake::decodeFrame(b.data(),b.size(),out)); put(b,8,2);
    put(b,16,9); assert(!wake::decodeFrame(b.data(),b.size(),out)); put(b,16,8);
    put(b,20,7); assert(!wake::decodeFrame(b.data(),b.size(),out)); put(b,20,8);
    b.push_back(0); assert(!wake::decodeFrame(b.data(),b.size(),out));
    assert(out.width==2 && out.rgba[0]==42);
    b.pop_back();
    for(size_t chunk=1;chunk<=b.size();++chunk) {
        wake::FrameStreamDecoder decoder;
        unsigned frames=0;
        auto sink=[&](wake::FramePacket&& frame) {
            assert(frame.width==2 && frame.rgba[0]==42);
            ++frames; return true;
        };
        for(size_t i=0;i<b.size();) {
            size_t n=std::min(chunk,b.size()-i);
            assert(decoder.feed(b.data()+i,n,sink)==wake::FrameStreamResult::ok);
            i+=n;
        }
        assert(frames==1 && !decoder.incomplete());
        assert(decoder.feed(b.data(),b.size()-1,sink)==wake::FrameStreamResult::ok);
        assert(decoder.incomplete());
        decoder.reset();
        assert(!decoder.incomplete());
    }
    wake::FrameStreamDecoder decoder;
    std::vector<uint8_t> joined=b;
    joined.insert(joined.end(),b.begin(),b.end());
    unsigned frames=0;
    auto sink=[&](wake::FramePacket&& frame) { assert(frame.width==2 && frame.rgba.size()==8); ++frames; return true; };
    assert(decoder.feed(joined.data(),joined.size(),sink)==wake::FrameStreamResult::ok);
    assert(frames==2);
    b[0]=0;
    assert(decoder.feed(b.data(),b.size(),sink)==wake::FrameStreamResult::invalid_header);
    assert(decoder.feed(joined.data(),joined.size(),sink)==wake::FrameStreamResult::invalid_header);
    decoder.reset();
    assert(decoder.feed(joined.data(),joined.size(),[&](wake::FramePacket&&) {
        return false;
    })==wake::FrameStreamResult::stopped);
    assert(!decoder.incomplete());
}
