//
// Created by fang on 2022/7/10.
//

#include <borealis/core/thread.hpp>
#include "bilibili.h"
#include "presenter/home_hots_history.hpp"

void HomeHotsHistoryRequest::onHotsHistoryList(const bilibili::HotsHistoryVideoListResult& result,
                                               const std::string& explain) {}
void HomeHotsHistoryRequest::onError(const std::string& error) {}

void HomeHotsHistoryRequest::requestData() {
    CHECK_REQUEST
    this->requestHotsHistoryVideoList();
}

void HomeHotsHistoryRequest::requestHotsHistoryVideoList() {
    CHECK_AND_SET_REQUEST
    ASYNC_RETAIN
    BILI::get_hots_history(
        [ASYNC_TOKEN](const bilibili::HotsHistoryVideoListResult& result, const std::string& explain) {
            brls::sync([ASYNC_TOKEN, result, explain]() {
                ASYNC_RELEASE
                this->onHotsHistoryList(result, explain);
                UNSET_REQUEST
            });
        },
        [ASYNC_TOKEN](BILI_ERR) {
            brls::sync([ASYNC_TOKEN, error]() {
                ASYNC_RELEASE
                this->onError(error);
                UNSET_REQUEST
            });
        });
}