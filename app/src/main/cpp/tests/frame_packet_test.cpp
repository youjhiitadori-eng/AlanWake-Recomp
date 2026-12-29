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
}
