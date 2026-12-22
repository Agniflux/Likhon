// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
//
// Likhon Fcitx5 engine. A thin shell around the Rust typing engine (likhon-ffi): it shows the word being typed as
// an underlined preedit and commits it when the word ends. One session per input context.

#include <fcitx/addonfactory.h>
#include <fcitx/addoninstance.h>
#include <fcitx/addonmanager.h>
#include <fcitx/candidatelist.h>
#include <fcitx/event.h>
#include <fcitx/inputcontext.h>
#include <fcitx/inputcontextmanager.h>
#include <fcitx/inputcontextproperty.h>
#include <fcitx/inputmethodengine.h>
#include <fcitx/inputmethodentry.h>
#include <fcitx/inputpanel.h>
#include <fcitx/instance.h>
#include <fcitx/text.h>
#include <fcitx/userinterface.h>
#include <fcitx-utils/capabilityflags.h>
#include <fcitx-utils/key.h>
#include <fcitx-utils/keysym.h>
#include <fcitx-utils/macros.h>

#include <cctype>
#include <cstdint>
#include <cstring>
#include <cstdlib>
#include <filesystem>
#include <fstream>
#include <iterator>
#include <memory>
#include <string>
#include <system_error>
#include <sys/stat.h>
#include <sys/types.h>
#include <sys/wait.h>
#include <unistd.h>
#include <utility>
#include <vector>

#include "likhon.h"

namespace {

const char *kAgreementDate = "2026-11-21";
const char *kDictionaryPath = "/usr/share/likhon/words.sqlite";
const char *kAgreementTool = "/usr/libexec/likhon/likhon-agreement";

std::string envOr(const char *name, const std::string &fallback) {
    const char *value = std::getenv(name);
    return value && *value ? std::string(value) : fallback;
}

std::string homeDir() { return envOr("HOME", std::string()); }
std::string configHome() { return envOr("XDG_CONFIG_HOME", homeDir() + "/.config"); }
std::string dataHome() { return envOr("XDG_DATA_HOME", homeDir() + "/.local/share"); }

std::string readFile(const std::string &path) {
    std::ifstream file(path);
    if (!file) {
        return {};
    }
    return std::string(std::istreambuf_iterator<char>(file), std::istreambuf_iterator<char>());
}

void trim(std::string &text) {
    while (!text.empty() && std::isspace(static_cast<unsigned char>(text.back()))) {
        text.pop_back();
    }
    while (!text.empty() && std::isspace(static_cast<unsigned char>(text.front()))) {
        text.erase(text.begin());
    }
}

bool agreementAccepted() {
    std::string text = readFile(configHome() + "/likhon/agreement");
    trim(text);
    return text == kAgreementDate;
}

void askAgreementOnce() {
    static bool asked = false;
    if (asked) {
        return;
    }
    asked = true;

    /* Double fork: the dialog outlives the key event, and no zombie stays behind. */
    pid_t pid = fork();
    if (pid == 0) {
        if (fork() == 0) {
            setsid();
            for (int fd = 3; fd < 1024; fd++) {
                close(fd);
            }
            const char *override = std::getenv("LIKHON_AGREEMENT");
            const char *tool = override && *override ? override : kAgreementTool;
            execl(tool, "likhon-agreement", static_cast<char *>(nullptr));
            _exit(1);
        }
        _exit(0);
    }
    if (pid > 0) {
        waitpid(pid, nullptr, 0);
    } else {
        asked = false;
    }
}

class LikhonState : public fcitx::InputContextProperty {
public:
    LikhonState() = default;
    ~LikhonState() override {
        if (session_) {
            likhon_session_free(session_);
        }
    }

    void init() {
        if (session_) {
            return;
        }
        session_ = likhon_session_new();
        if (!session_) {
            return;
        }
        const char *dictionary = std::getenv("LIKHON_DICTIONARY");
        likhon_session_load_dictionary(session_, dictionary && *dictionary ? dictionary : kDictionaryPath);
        std::string dir = dataHome() + "/likhon";
        std::error_code error;
        std::filesystem::create_directories(dir, error);
        chmod(dir.c_str(), 0700);
        std::string database = dir + "/user.sqlite";
        likhon_session_open_user_data(session_, database.c_str());
        chmod(database.c_str(), 0600);
        loadSettings();
    }

    // ~/.config/likhon/settings.json, read again only when it changed (as in the IBus engine): at activation and
    // before each new word, so an edit applies without restarting Fcitx5 and without depending on a focus change.
    void loadSettings() {
        if (!session_) {
            return;
        }
        std::string path = configHome() + "/likhon/settings.json";
        struct stat st {};
        int64_t mtime = 0;
        if (stat(path.c_str(), &st) == 0) {
            mtime = static_cast<int64_t>(st.st_mtim.tv_sec) * 1000000000 + st.st_mtim.tv_nsec;
        }
        if (mtime == settingsMtime_) {
            return;
        }
        settingsMtime_ = mtime;
        std::string json = mtime ? readFile(path) : std::string();
        likhon_session_apply_settings(session_, json.empty() ? "{}" : json.c_str());
    }

    LikhonSession *session() const { return session_; }
    bool inWord() const { return inWord_; }
    void setInWord(bool value) { inWord_ = value; }
    bool privateField() const { return privateField_; }
    void setPrivateField(bool value) { privateField_ = value; }

private:
    LikhonSession *session_ = nullptr;
    bool privateField_ = false;
    bool inWord_ = false;
    int64_t settingsMtime_ = 0;
};

class LikhonEngine : public fcitx::InputMethodEngineV2 {
public:
    explicit LikhonEngine(fcitx::Instance *instance) : instance_(instance) {
        instance_->inputContextManager().registerProperty("likhon", &factory_);
    }
    ~LikhonEngine() override = default;

    void keyEvent(const fcitx::InputMethodEntry &entry, fcitx::KeyEvent &keyEvent) override;
    void activate(const fcitx::InputMethodEntry &entry, fcitx::InputContextEvent &event) override;
    void deactivate(const fcitx::InputMethodEntry &entry, fcitx::InputContextEvent &event) override;
    void reset(const fcitx::InputMethodEntry &entry, fcitx::InputContextEvent &event) override;
    std::vector<fcitx::InputMethodEntry> listInputMethods() override;

private:
    void show(fcitx::InputContext *ic, LikhonSession *session, const char *commit, const char *preedit);
    void endWord(fcitx::InputContext *ic, LikhonSession *session);
    void clearPanel(fcitx::InputContext *ic);

    fcitx::Instance *instance_;
    fcitx::SimpleInputContextPropertyFactory<LikhonState> factory_;
};

void LikhonEngine::show(fcitx::InputContext *ic, LikhonSession *session, const char *commit, const char *preedit) {
    auto &panel = ic->inputPanel();
    if (auto *state = ic->propertyFor(&factory_)) {
        state->setInWord(preedit && *preedit);
    }
    int rows = likhon_session_row_count(session);
    if (rows > 0) {
        auto list = std::make_unique<fcitx::CommonCandidateList>();
        list->setPageSize(9);
        for (int i = 0; i < rows; i++) {
            list->append<fcitx::DisplayOnlyCandidateWord>(fcitx::Text(likhon_session_row(session, i)));
        }
        // setGlobalCursorIndex and setPage exist in every Fcitx5 5.1 release; setCursorIndex only from 5.1.9.
        int selected = likhon_session_selected(session);
        if (selected >= 0 && selected < rows) {
            list->setGlobalCursorIndex(selected);
            list->setPage(selected / list->pageSize());
        }
        panel.setCandidateList(std::move(list));
    } else {
        panel.setCandidateList(nullptr);
    }

    if (commit && *commit) {
        ic->commitString(commit);
    }
    // The word being typed is underlined, as in the IBus engine: GTK and Qt draw no underline unless the text asks for
    // one. An application that cannot show it in place gets it in the Fcitx5 panel instead.
    fcitx::Text text;
    if (preedit && *preedit) {
        text.append(preedit, fcitx::TextFormatFlag::Underline);
        text.setCursor(static_cast<int>(std::strlen(preedit)));
    }
    if (ic->capabilityFlags().test(fcitx::CapabilityFlag::Preedit)) {
        panel.setClientPreedit(text);
        panel.setPreedit(fcitx::Text());
    } else {
        panel.setClientPreedit(fcitx::Text());
        panel.setPreedit(text);
    }
    ic->updatePreedit();
    // Fcitx5 redraws the suggestion list only when asked.
    ic->updateUserInterface(fcitx::UserInterfaceComponent::InputPanel);
}

void LikhonEngine::clearPanel(fcitx::InputContext *ic) {
    if (auto *state = ic->propertyFor(&factory_)) {
        state->setInWord(false);
    }
    ic->inputPanel().reset();
    ic->updatePreedit();
    ic->updateUserInterface(fcitx::UserInterfaceComponent::InputPanel);
}

void LikhonEngine::endWord(fcitx::InputContext *ic, LikhonSession *session) {
    const char *commit = nullptr;
    const char *preedit = nullptr;
    likhon_session_reset(session, &commit, &preedit);
    show(ic, session, commit, preedit);
}

void LikhonEngine::keyEvent(const fcitx::InputMethodEntry &entry, fcitx::KeyEvent &keyEvent) {
    FCITX_UNUSED(entry);
    if (keyEvent.isRelease()) {
        return;
    }

    fcitx::InputContext *ic = keyEvent.inputContext();
    if (!ic) {
        return;
    }
    auto *state = ic->propertyFor(&factory_);
    if (!state) {
        return;
    }
    state->init();
    LikhonSession *session = state->session();
    if (!session) {
        return;
    }

    if (!agreementAccepted()) {
        askAgreementOnce();
        return;
    }
    if (!state->inWord()) {
        state->loadSettings();
    }

    bool privateField = ic->capabilityFlags().testAny(fcitx::CapabilityFlag::PasswordOrSensitive);
    if (privateField != state->privateField()) {
        if (privateField) {
            const char *pendingCommit = nullptr;
            const char *pendingPreedit = nullptr;
            likhon_session_cancel(session, &pendingCommit, &pendingPreedit);
            clearPanel(ic);
        }
        state->setPrivateField(privateField);
        likhon_session_set_private(session, privateField ? 1 : 0);
    }

    const fcitx::Key key = keyEvent.key();
    const fcitx::KeyStates states = key.states();
    if (states.test(fcitx::KeyState::Ctrl) || states.test(fcitx::KeyState::Alt) ||
        states.test(fcitx::KeyState::Super)) {
        endWord(ic, session);
        return;
    }

    const fcitx::KeySym sym = key.sym();
    const char *commit = nullptr;
    const char *preedit = nullptr;

    if (sym == FcitxKey_BackSpace) {
        int used = likhon_session_backspace(session, &commit, &preedit);
        if (used) {
            show(ic, session, commit, preedit);
            keyEvent.filterAndAccept();
        }
        return;
    }
    if (sym == FcitxKey_Escape) {
        int used = likhon_session_cancel(session, &commit, &preedit);
        if (used) {
            show(ic, session, commit, preedit);
            keyEvent.filterAndAccept();
        }
        return;
    }

    if (likhon_session_row_count(session) > 0) {
        if (sym == FcitxKey_Up || sym == FcitxKey_Down) {
            int used = likhon_session_move(session, sym == FcitxKey_Down, &commit, &preedit);
            show(ic, session, commit, preedit);
            if (used) {
                keyEvent.filterAndAccept();
            }
            return;
        }
        if (sym == FcitxKey_Return || sym == FcitxKey_KP_Enter) {
            int used = likhon_session_accept(session, &commit, &preedit);
            show(ic, session, commit, preedit);
            if (used) {
                keyEvent.filterAndAccept();
            }
            return;
        }
    }

    if (sym == FcitxKey_Shift_L || sym == FcitxKey_Shift_R || sym == FcitxKey_Caps_Lock) {
        return;
    }

    uint32_t ch = fcitx::Key::keySymToUnicode(sym);
    if (ch == 0 || ch < 0x20 || ch == 0x7f) {
        endWord(ic, session);
        return;
    }

    int used = likhon_session_key(session, ch, &commit, &preedit);
    show(ic, session, commit, preedit);
    if (used) {
        keyEvent.filterAndAccept();
    }
}

void LikhonEngine::activate(const fcitx::InputMethodEntry &entry, fcitx::InputContextEvent &event) {
    FCITX_UNUSED(entry);
    auto *state = event.inputContext()->propertyFor(&factory_);
    if (state) {
        state->init();
        state->loadSettings();
    }
}

void LikhonEngine::deactivate(const fcitx::InputMethodEntry &entry, fcitx::InputContextEvent &event) {
    FCITX_UNUSED(entry);
    fcitx::InputContext *ic = event.inputContext();
    auto *state = ic->propertyFor(&factory_);
    if (!state || !state->session()) {
        return;
    }
    // Switching input method: the word ends and is typed, as in the IBus engine.
    // Focus out: Fcitx5, or the application itself (ClientUnfocusCommit), already types the word shown in place, so
    // typing it here as well would put it in twice. The word still ends here, so it is learned.
    const bool shownInPlace = ic->capabilityFlags().test(fcitx::CapabilityFlag::Preedit);
    if (event.type() == fcitx::EventType::InputContextFocusOut && shownInPlace) {
        const char *commit = nullptr;
        const char *preedit = nullptr;
        likhon_session_reset(state->session(), &commit, &preedit);
        clearPanel(ic);
        return;
    }
    endWord(ic, state->session());
}

void LikhonEngine::reset(const fcitx::InputMethodEntry &entry, fcitx::InputContextEvent &event) {
    FCITX_UNUSED(entry);
    fcitx::InputContext *ic = event.inputContext();
    auto *state = ic->propertyFor(&factory_);
    if (!state || !state->session()) {
        return;
    }
    const char *commit = nullptr;
    const char *preedit = nullptr;
    likhon_session_cancel(state->session(), &commit, &preedit);
    clearPanel(ic);
}

std::vector<fcitx::InputMethodEntry> LikhonEngine::listInputMethods() {
    std::vector<fcitx::InputMethodEntry> methods;
    fcitx::InputMethodEntry entry("likhon", "Likhon", "bn", "likhon");
    entry.setNativeName("লিখন").setIcon("input-keyboard");
    methods.push_back(std::move(entry));
    return methods;
}

class LikhonFactory : public fcitx::AddonFactory {
public:
    fcitx::AddonInstance *create(fcitx::AddonManager *manager) override {
        return new LikhonEngine(manager->instance());
    }
};

} // namespace

// Fcitx5 5.1.12 and later look up a factory named after the addon, and older releases only the unnamed one. Built
// against 5.1.12 or later, export both, so the addon also loads in an older Fcitx5 5.1.
#ifdef FCITX_ADDON_FACTORY_V2_BACKWARDS
FCITX_ADDON_FACTORY_V2_BACKWARDS(likhon, LikhonFactory)
#else
FCITX_ADDON_FACTORY(LikhonFactory)
#endif
