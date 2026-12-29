#include <sys/stat.h>
#include <fstream>
#include <cstdint>
#include <string>
#include <array>

namespace wake {
bool gameExists(const std::string& path) {
    struct stat s{};
    return stat(path.c_str(), &s) == 0 && S_ISREG(s.st_mode);
}
enum class RuntimeState { MissingGame = -1, InvalidExecutable = -3, MissingComponent = -4, AdapterUnavailable = -5 };
struct RuntimeReport { RuntimeState state; std::string detail; };
static bool validWindowsExe(const std::string& path) {
    std::ifstream f(path, std::ios::binary | std::ios::ate);
    const auto size = f.tellg();
    if (size < 64) return false;
    unsigned char h[64]{};
    f.seekg(0); if (!f.read(reinterpret_cast<char*>(h), 64)) return false;
    if (h[0] != 0x4d || h[1] != 0x5a) return false;
    uint32_t offset = uint32_t(h[60]) | (uint32_t(h[61]) << 8) | (uint32_t(h[62]) << 16) | (uint32_t(h[63]) << 24);
    if (offset < 64 || offset > static_cast<uint64_t>(size) - 24) return false;
    unsigned char pe[24]{}; f.seekg(offset);
    if (!f.read(reinterpret_cast<char*>(pe), 24)) return false;
    if (pe[0] != 0x50 || pe[1] != 0x45 || pe[2] != 0 || pe[3] != 0) return false;
    uint16_t machine = uint16_t(pe[4]) | (uint16_t(pe[5]) << 8);
    uint16_t sections = uint16_t(pe[6]) | (uint16_t(pe[7]) << 8);
    uint16_t optional = uint16_t(pe[20]) | (uint16_t(pe[21]) << 8);
    if ((machine != 0x014c && machine != 0x8664) || sections == 0 || sections > 96) return false;
    const uint64_t minimum = machine == 0x014c ? 224 : 240;
    const uint64_t table = uint64_t(offset) + 24 + optional;
    if (optional < minimum || table > static_cast<uint64_t>(size) ||
        uint64_t(sections) * 40 > static_cast<uint64_t>(size) - table) return false;
    unsigned char magic[2]{}; if (!f.read(reinterpret_cast<char*>(magic), 2)) return false;
    return machine == 0x014c ? magic[0] == 0x0b && magic[1] == 0x01 : magic[0] == 0x0b && magic[1] == 0x02;
}
static RuntimeReport inspectRuntime(const std::string& game, const std::string& runtime) {
    if (!gameExists(game)) return {RuntimeState::MissingGame, "Game executable missing: " + game};
    if (!validWindowsExe(game)) return {RuntimeState::InvalidExecutable, "Invalid or unsupported Windows x86/x64 PE executable: " + game};

    // Match RuntimeInstaller's actual on-disk layout. This is only a layout
    // validation; it does not claim that Wine, FEX, graphics or audio can run.
    constexpr std::array<const char*, 6> files{
        ".wakedroid-runtime",
        "proton/bin/wine",
        "proton/bin/wineboot",
        "proton/bin/wineserver",
        "proton/lib/wine/aarch64-unix/ntdll.so",
        "prefix/.wine/drive_c/windows/system32/libarm64ecfex.dll"
    };
    for (auto p : files) {
        struct stat s{};
        auto full = runtime + "/" + p;
        if (stat(full.c_str(), &s) != 0 || !S_ISREG(s.st_mode))
            return {RuntimeState::MissingComponent, "Installed WakeDroid runtime component missing: " + full};
    }
    constexpr const char* wow64 = "prefix/.wine/drive_c/windows/system32/libwow64fex.dll";
    struct stat s{};
    const std::string full = runtime + "/" + wow64;
    if (stat(full.c_str(), &s) != 0 || !S_ISREG(s.st_mode))
        return {RuntimeState::MissingComponent, "Installed WakeDroid runtime component missing: " + full};

    // Deliberately fail closed until the Android display/input execution adapter
    // and the game's complete dependency chain are implemented and verified.
    return {RuntimeState::AdapterUnavailable,
            "Installed Proton ARM64EC/FEX layout is present, but the Android game execution adapter, X11 display/input bridge and audio path are not implemented; game launch remains disabled."};
}
int preflight(const std::string& game, const std::string& runtime, std::string& diagnostic) {
    auto report = inspectRuntime(game, runtime);
    diagnostic = report.detail;
    return static_cast<int>(report.state);
}
}
