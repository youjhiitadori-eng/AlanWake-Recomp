#include <sys/stat.h>
#include <string>
#include <array>

namespace wake {
bool gameExists(const std::string& path) {
    struct stat s{};
    return stat(path.c_str(), &s) == 0 && S_ISREG(s.st_mode);
}
std::string preflight(const std::string& game, const std::string& runtime) {
    if (!gameExists(game)) return "Game executable missing: " + game;
    constexpr std::array<const char*, 4> files{
        "bin/box64", "bin/wine", "bin/wineserver", "manifest.sha256"
    };
    for (auto p : files) {
        struct stat s{};
        auto full = runtime + "/" + p;
        if (stat(full.c_str(), &s) != 0 || !S_ISREG(s.st_mode))
            return "Runtime component missing: " + full;
    }
    return "Runtime core paths exist; Wine launch/display/input remain unverified.";
}
}
