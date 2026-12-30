// Standalone same-UID diagnostic producer for WakeDroid's WDRG v1 socket.
// Build with the Android NDK for arm64-v8a, push to the device, then run while
// GameActivity has an active Surface. This is a transport smoke test, not a game capture adapter.
#include <sys/socket.h>
#include <sys/un.h>
#include <sys/types.h>
#include <unistd.h>
#include <cerrno>
#include <cstddef>
#include <cstdint>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <string>
#include <vector>
#include <algorithm>

namespace {
void put32(std::vector<uint8_t>& b, size_t at, uint32_t v) {
    for (unsigned i=0;i<4;++i) b[at+i]=static_cast<uint8_t>(v>>(8*i));
}
bool writeAll(int fd,const uint8_t* data,size_t size) {
    while(size) {
        ssize_t n=::send(fd,data,size,MSG_NOSIGNAL);
        if(n<0 && errno==EINTR) continue;
        if(n<=0) return false;
        data+=n; size-=static_cast<size_t>(n);
    }
    return true;
}
bool sendFragmented(int fd,const std::vector<uint8_t>& frame) {
    const size_t chunks[]={1,3,7,13};
    size_t offset=0, index=0;
    while(offset<frame.size()) {
        size_t n=std::min(chunks[index++%4],frame.size()-offset);
        if(!writeAll(fd,frame.data()+offset,n)) return false;
        offset+=n;
    }
    return true;
}
std::vector<uint8_t> makeFrame(unsigned tick) {
    // 2x2 RGBA: each pixel changes with tick, making repeated frames visible.
    std::vector<uint8_t> b(24+16,0);
    b[0]='W';b[1]='D';b[2]='R';b[3]='G';
    put32(b,4,1); put32(b,8,2); put32(b,12,2);
    put32(b,16,8); put32(b,20,16);
    const uint8_t pixels[16]={
        255,static_cast<uint8_t>(tick),0,255, 0,255,static_cast<uint8_t>(tick),255,
        0,0,255,255, static_cast<uint8_t>(tick),255,255,255
    };
    std::memcpy(b.data()+24,pixels,sizeof(pixels));
    return b;
}
}
int main(int argc,char** argv) {
    const std::string name=argc>1?argv[1]:("wakedroid-frame-"+std::to_string(::getuid()));
    if(name.empty()||name.size()>=sizeof(((sockaddr_un*)nullptr)->sun_path)||name.find('/')!=std::string::npos) {
        std::fprintf(stderr,"Invalid abstract socket name\\n"); return 2;
    }
    int fd=::socket(AF_UNIX,SOCK_STREAM,0);
    if(fd<0){std::perror("socket");return 3;}
    sockaddr_un addr{}; addr.sun_family=AF_UNIX; addr.sun_path[0]='\\0';
    std::memcpy(addr.sun_path+1,name.data(),name.size());
    socklen_t len=static_cast<socklen_t>(offsetof(sockaddr_un,sun_path)+1+name.size());
    if(::connect(fd,reinterpret_cast<sockaddr*>(&addr),len)!=0) {
        std::perror("connect");::close(fd);return 4;
    }
    for(unsigned i=0;i<120;++i) {
        const auto frame=makeFrame(i*2);
        if(!sendFragmented(fd,frame)) {
            std::perror("send frame");::close(fd);return 5;
        }
        usleep(16667);
    }
    ::shutdown(fd,SHUT_WR);::close(fd);
    std::puts("Sent 120 fragmented WDRG v1 test frames; disconnect complete.");
    return 0;
}
