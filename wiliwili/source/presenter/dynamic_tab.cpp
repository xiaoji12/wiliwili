//
// Created by fang on 2022/8/19.
//

#include <borealis/core/i18n.hpp>
#include <borealis/core/thread.hpp>
#include "bilibili.h"
#include "presenter/dynamic_tab.hpp"
#include "utils/config_helper.hpp"

using namespace brls::literals;

void DynamicTabRequest::onUpList(const bilibili::DynamicUpListResultWrapper &result) {}

void DynamicTabRequest::onError(const std::string &error) {}

void DynamicTabRequest::requestData() {
    CHECK_REQUEST
    this->requestUpList();
}

void DynamicTabRequest::requestUpList() {
    auto mid = ProgramConfig::instance().getUserID();
    if (mid.empty() || mid == "0") {
        this->onError("wiliwili/home/common/no_login"_i18n);
        return;
    }
    CHECK_AND_SET_REQUEST
    ASYNC_RETAIN
    BILI::dynamic_up_list(
        [ASYNC_TOKEN](const bilibili::DynamicUpListResultWrapper &result) {
            brls::sync([ASYNC_TOKEN, result]() {
                ASYNC_RELEASE
                this->onUpList(result);
                UNSET_REQUEST
            });
        },
        [ASYNC_TOKEN](BILI_ERR) {
            brls::sync([ASYNC_TOKEN, code, error]() {
                ASYNC_RELEASE
                if (code == -6) {
                    this->onError("账号未登录");
                } else {
                    this->onError(error);
                }
                UNSET_REQUEST
            });
        });
}