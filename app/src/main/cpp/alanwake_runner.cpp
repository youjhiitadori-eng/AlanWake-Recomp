#include <sys/stat.h>
#include <unistd.h>
#include <cstdio>
#include <string>

static bool regular(const std::string& p) {
    struct stat s{};
    return stat(p.c_str(), &s) == 0 && S_ISREG(s.st_mode);
}
int main(int argc, char** argv) {
    if (argc != 3 || std::string(argv[1]) != "--check") {
        std::fprintf(stderr, "Usage: alanwake-runner --check RUNTIME_DIR\n");
        return 64;
    }
    const std::string root = argv[2];
    for (const char* p : {"bin/box64", "bin/wine", "bin/wineserver", "bin/display-server", "bin/input-receiver", "dxvk/x32/d3d10core.dll", "dxvk/x32/d3d11.dll", "dxvk/x32/dxgi.dll", "dxvk/x64/d3d10core.dll", "dxvk/x64/d3d11.dll", "dxvk/x64/dxgi.dll", "manifest.sha256"}) {
        if (!regular(root + "/" + p)) {
            std::fprintf(stderr, "Missing runtime component: %s\n", p);
            return 2;
        }
    }
    std::puts("Runtime layout present; execution, display and input not verified.");
    return 0;
}
