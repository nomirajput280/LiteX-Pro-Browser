#pragma once
#include <string>

namespace litex {

class BrowserController {
public:
    virtual ~BrowserController() = default;
    virtual void OpenUrl(const std::string& url) = 0;
    virtual void NewTab() = 0;
    virtual void CloseTab() = 0;
    virtual void Reload() = 0;
};

} // namespace litex
