//
// Created by fang on 2022/7/10.
//

#include <borealis/core/thread.hpp>
#include "bilibili.h"
#include "bilibili/result/home_hots_all_result.h"
#include "presenter/home_hots_all.hpp"

void HomeHotsAllRequest::requestData(bool refresh) {
    CHECK_REQUEST
    if (refresh) {
        requestPage = 1;
    }
    this->requestHotsAllVideoList(requestPage, 40);
    requestPage++;
}

void HomeHotsAllRequest::requestHotsAllVideoList(int index, int num) {
    CHECK_AND_SET_REQUEST
    ASYNC_RETAIN
    BILI::get_hots_all(
        index, num,
        [ASYNC_TOKEN, index](const bilibili::HotsAllVideoListResult &result, bool no_more) {
            brls::sync([ASYNC_TOKEN, index, result, no_more]() {
                ASYNC_RELEASE
                if (no_more) {
                } else {
                    this->onHotsAllVideoList(result, index);
                }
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
