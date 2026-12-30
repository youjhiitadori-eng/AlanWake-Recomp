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
static bool validWindowsExe(const std::string& path, uint16_t* detectedMachine = nullptr) {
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
    const bool validMagic = machine == 0x014c
            ? magic[0] == 0x0b && magic[1] == 0x01
            : magic[0] == 0x0b && magic[1] == 0x02;
    if (validMagic && detectedMachine) *detectedMachine = machine;
    return validMagic;
}
static RuntimeReport inspectRuntime(const std::string& game, const std::string& runtime) {
    if (!gameExists(game)) return {RuntimeState::MissingGame, "Game executable missing: " + game};
    uint16_t gameMachine = 0;
    if (!validWindowsExe(game, &gameMachine))
        return {RuntimeState::InvalidExecutable, "Invalid or unsupported Windows x86/x64 PE executable: " + game};
    const char* gameArchitecture = gameMachine == 0x014c ? "x86 (32-bit)" : "x86-64 (64-bit)";

    // These paths mirror RuntimeInstaller.verifyInstalledLayout/verifyProton.
    // A successful check means files exist, not that the runtime can launch games.
    constexpr std::array<const char*, 8> files{
        ".wakedroid-runtime",
        "proton/profile.json",
        "proton/bin/wineserver",
        "proton/lib/wine/aarch64-unix/wine",
        "proton/lib/wine/aarch64-unix/ntdll.so",
        "prefix/.wine/drive_c/windows/system32/libarm64ecfex.dll",
        "prefix/.wine/drive_c/windows/system32/FEXOfflineCompiler32.exe",
        "prefix/.wine/drive_c/windows/system32/FEXOfflineCompiler64.exe"
    };
    for (auto p : files) {
        struct stat s{};
        auto full = runtime + "/" + p;
        if (stat(full.c_str(), &s) != 0 || !S_ISREG(s.st_mode))
            return {RuntimeState::MissingComponent, "Installed WakeDroid runtime component missing: " + full};
    }
    constexpr std::array<const char*, 3> launchFiles{
        "proton/bin/wine",
        "proton/bin/wineboot",
        "proton/bin/wineserver"
    };
    for (auto p : launchFiles) {
        struct stat executable{};
        const std::string fullPath = runtime + "/" + p;
        if (stat(fullPath.c_str(), &executable) != 0 || !S_ISREG(executable.st_mode))
            return {RuntimeState::MissingComponent, "Required Wine launcher component missing: " + fullPath};
        if ((executable.st_mode & (S_IXUSR | S_IXGRP | S_IXOTH)) == 0)
            return {RuntimeState::MissingComponent, "Wine launcher is not marked executable: " + fullPath};
    }

    constexpr const char* wow64 = "prefix/.wine/drive_c/windows/system32/libwow64fex.dll";
    struct stat s{};
    const std::string full = runtime + "/" + wow64;
    if (stat(full.c_str(), &s) != 0 || !S_ISREG(s.st_mode))
        return {RuntimeState::MissingComponent, "Installed WakeDroid runtime component missing: " + full};

    struct stat driveLink{};
    const std::string drivePath = runtime + "/prefix/.wine/dosdevices/z:";
    if (lstat(drivePath.c_str(), &driveLink) != 0 || !S_ISLNK(driveLink.st_mode))
        return {RuntimeState::MissingComponent, "WakeDroid Z: drive mapping is missing: " + drivePath};

    return {RuntimeState::AdapterUnavailable,
            std::string("Game PE architecture: ") + gameArchitecture +
            ". Proton ARM64EC/FEX files are present. Android game execution, X11 display/input and audio adapters are still unavailable; game launch remains disabled."};
}
int preflight(const std::string& game, const std::string& runtime, std::string& diagnostic) {
    auto report = inspectRuntime(game, runtime);
    diagnostic = report.detail;
    return static_cast<int>(report.state);
}
}
