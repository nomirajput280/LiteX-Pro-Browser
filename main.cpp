#include <iostream>
#include "litex/BrowserController.h"
#include "litex/Branding.h"

namespace {
class DesktopController final : public litex::BrowserController {
public:
    void OpenUrl(const std::string& url) override {
        std::cout << "LiteX Chromium navigation: " << url << "\n";
    }
    void NewTab() override { std::cout << "new tab\n"; }
    void CloseTab() override { std::cout << "close tab\n"; }
    void Reload() override { std::cout << "reload\n"; }
};
}

int main(int argc, char** argv) {
    DesktopController browser;
    browser.NewTab();
    browser.OpenUrl(argc > 1 ? argv[1] : "https://www.google.com");
    return 0;
}
