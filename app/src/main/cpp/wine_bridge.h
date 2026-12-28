#pragma once
#include <string>
namespace wake {
bool gameExists(const std::string& path);
std::string preflight(const std::string& game, const std::string& runtime);
}
