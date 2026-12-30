#include "../wine_bridge.h"
#include <cassert>
#include <filesystem>
#include <fstream>
#include <cstdio>
#include <string>
namespace fs = std::filesystem;
static void pe(const fs::path& p, unsigned machine, unsigned magic) {
    unsigned char b[368]{};
    b[0]='M'; b[1]='Z'; b[60]=64;
    b[64]='P'; b[65]='E'; b[68]=machine; b[69]=machine>>8;
    b[70]=1; unsigned optional=machine==0x14c?224:240; b[84]=optional; b[85]=optional>>8;
    b[88]=magic; b[89]=magic>>8;
    std::ofstream f(p,std::ios::binary);
    f.write(reinterpret_cast<char*>(b),sizeof b);
}
int main() {
    auto root=fs::temp_directory_path()/"wakedroid-preflight-test";
    fs::remove_all(root);
    fs::create_directories(root/"runtime/proton/bin");
    fs::create_directories(root/"runtime/proton/lib/wine/aarch64-unix");
    fs::create_directories(root/"runtime/prefix/.wine/drive_c/windows/system32");
    std::string detail;
    auto check=[&](int expected){
        int actual=wake::preflight((root/"game.exe").string(),(root/"runtime").string(),detail);
        if(actual!=expected) {std::fprintf(stderr,"expected %d got %d: %s\n",expected,actual,detail.c_str()); std::abort();}
        assert(!detail.empty());
    };
    check(-1);
    {std::ofstream f(root/"game.exe"); f<<"not a PE";}
    check(-3);
    pe(root/"game.exe",0x14c,0x10b); check(-4);
    pe(root/"game.exe",0x8664,0x20b); check(-4);
    pe(root/"game.exe",0x14c,0x20b); check(-3);
    pe(root/"game.exe",0x14c,0x10b);
    fs::resize_file(root/"game.exe",100); check(-3);
    pe(root/"game.exe",0x14c,0x10b);

    {std::ofstream f(root/"runtime/.wakedroid-runtime"); f<<"verified marker";}
    check(-4);
    {std::ofstream f(root/"runtime/proton/profile.json"); f<<"{}";}
    {std::ofstream f(root/"runtime/proton/bin/wineserver"); f<<"placeholder";}
    {std::ofstream f(root/"runtime/proton/bin/wine"); f<<"placeholder";}
    {std::ofstream f(root/"runtime/proton/bin/wineboot"); f<<"placeholder";}
    for (const auto& name : {"wine", "wineboot", "wineserver"}) {
        fs::permissions(root/"runtime/proton/bin"/name,
                fs::perms::owner_read | fs::perms::owner_write | fs::perms::owner_exec,
                fs::perm_options::replace);
    }
    {std::ofstream f(root/"runtime/proton/lib/wine/aarch64-unix/wine"); f<<"placeholder";}
    {std::ofstream f(root/"runtime/proton/lib/wine/aarch64-unix/ntdll.so"); f<<"placeholder";}
    {std::ofstream f(root/"runtime/prefix/.wine/drive_c/windows/system32/libarm64ecfex.dll"); f<<"placeholder";}
    check(-4);
    {std::ofstream f(root/"runtime/prefix/.wine/drive_c/windows/system32/libwow64fex.dll"); f<<"placeholder";}
    // Native preflight must reject the same incomplete FEX payload as Java installer.
    {std::ofstream f(root/"runtime/prefix/.wine/drive_c/windows/system32/FEXOfflineCompiler32.exe"); f<<"placeholder";}
    check(-4);
    {std::ofstream f(root/"runtime/prefix/.wine/drive_c/windows/system32/FEXOfflineCompiler64.exe"); f<<"placeholder";}
    check(-4);
    fs::create_directories(root/"runtime/prefix/.wine/dosdevices");
    fs::create_symlink("Z:/",root/"runtime/prefix/.wine/dosdevices/z:");
    check(-5);
    assert(detail.find("X11 display/input")!=std::string::npos);
    fs::remove_all(root);
}
