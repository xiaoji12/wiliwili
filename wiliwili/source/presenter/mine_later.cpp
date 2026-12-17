//
// Created by 贾海峰 on 2023/7/7.
//

#include <borealis/core/i18n.hpp>
#include <borealis/core/thread.hpp>
#include "bilibili.h"
#include "presenter/mine_later.hpp"
#include "utils/config_helper.hpp"

using namespace brls::literals;

void MineLaterRequest::onWatchLaterList(const bilibili::WatchLaterListWrapper& result) {}

void MineLaterRequest::onError(const std::string& error) {}

void MineLaterRequest::requestData(bool refresh) { this->requestWatchLaterList(); }

void MineLaterRequest::requestWatchLaterList() {
    auto mid = ProgramConfig::instance().getUserID();
    if (mid.empty() || mid == "0") {
        this->onError("wiliwili/home/common/no_login"_i18n);
        return;
    }
    ASYNC_RETAIN
    BILI::getWatchLater(
        [ASYNC_TOKEN](const auto& result) {
            brls::sync([ASYNC_TOKEN, result]() {
                ASYNC_RELEASE
                this->onWatchLaterList(result);
            });
        },
        [ASYNC_TOKEN](BILI_ERR) {
            brls::sync([ASYNC_TOKEN, error]() {
                ASYNC_RELEASE
                this->onError(error);
            });
        });
}