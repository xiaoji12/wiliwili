//
// Created by fang on 2022/6/1.
//

#pragma once

#include "bilibili.h"
#include "bilibili/result/home_result.h"
#include "bilibili/result/mine_result.h"
#include <borealis/core/logger.hpp>
#include <borealis/core/thread.hpp>
#include "presenter.h"
#include "utils/config_helper.hpp"

class UserHome : public Presenter {
public:
    virtual void onError() {}
    virtual void onUserInfo(const bilibili::UserResult& data) {}
    virtual void onUserDynamicStat(const bilibili::UserDynamicCount& data) {}
    virtual void onUserRelationStat(const bilibili::UserRelationStat& data) {}
    virtual void onUserNotLogin() {}

    void requestData() {
        this->getUserInfo();
        auto mid = ProgramConfig::instance().getUserID();
        this->getUserDynamicStat(mid);
        this->getUserRelationStat(mid);
    }

    void getUserInfo() {
        ASYNC_RETAIN
        BILI::get_my_info(
            [ASYNC_TOKEN](const bilibili::UserResult& data) {
                brls::sync([ASYNC_TOKEN, data]() {
                    ASYNC_RELEASE
                    this->userInfo = data;
                    this->onUserInfo(this->userInfo);
                });
            },
            [ASYNC_TOKEN](BILI_ERR) {
                brls::Logger::error("getUserInfo: {}", error);
                brls::sync([ASYNC_TOKEN]() {
                    ASYNC_RELEASE
                    this->onUserNotLogin();
                });
            });
    }

    void getUserDynamicStat(const std::string& mid) {
        ASYNC_RETAIN
        BILI::get_user_dynamic_count(
            mid,
            [ASYNC_TOKEN](const bilibili::UserDynamicCount& data) {
                brls::sync([ASYNC_TOKEN, data]() {
                    ASYNC_RELEASE
                    this->onUserDynamicStat(data);
                });
            },
            [ASYNC_TOKEN](BILI_ERR) {
                brls::Logger::error("getUserDynamicStat: {}", error);
                brls::sync([ASYNC_TOKEN]() {
                    ASYNC_RELEASE
                });
            });
    }

    void getUserRelationStat(const std::string& mid) {
        ASYNC_RETAIN
        BILI::get_user_relation(
            mid,
            [ASYNC_TOKEN](const bilibili::UserRelationStat& data) {
                brls::sync([ASYNC_TOKEN, data]() {
                    ASYNC_RELEASE
                    this->onUserRelationStat(data);
                });
            },
            [ASYNC_TOKEN](BILI_ERR) {
                brls::Logger::error("getUserRelationStat: {}", error);
                brls::sync([ASYNC_TOKEN]() {
                    ASYNC_RELEASE
                });
            });
    }

private:
    bilibili::UserResult userInfo;
};
