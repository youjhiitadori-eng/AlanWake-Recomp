#pragma once
#include <string>
namespace wake {
bool gameExists(const std::string& path);
int preflight(const std::string& game, const std::string& runtime, std::string& diagnostic);
}
