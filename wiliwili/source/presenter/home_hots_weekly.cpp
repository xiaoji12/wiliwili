//
// Created by fang on 2022/7/10.
//

#include <borealis/core/i18n.hpp>
#include <borealis/core/thread.hpp>
#include "bilibili.h"
#include "presenter/home_hots_weekly.hpp"

using namespace brls::literals;

void HomeHotsWeeklyRequest::requestData() { this->requestHotsWeeklyList(); }

void HomeHotsWeeklyRequest::requestHotsWeeklyList() {
    ASYNC_RETAIN
    BILI::get_hots_weekly_list(
        [ASYNC_TOKEN](const bilibili::HotsWeeklyListResult& result) {
            brls::sync([ASYNC_TOKEN, result]() {
                ASYNC_RELEASE
                this->onHotsWeeklyList(result);
                this->weeklyList = result;

                // 获取到列表后，自动加载最新一期
                if (!result.empty()) {
                    this->requestHotsWeeklyVideoList(result[0].number);
                }
            });
        },
        [ASYNC_TOKEN](BILI_ERR) {
            brls::sync([ASYNC_TOKEN, error]() {
                ASYNC_RELEASE
                this->onError(error);
            });
        });
}

void HomeHotsWeeklyRequest::requestHotsWeeklyVideoList(int number) {
    ASYNC_RETAIN
    BILI::get_hots_weekly(
        number,
        [ASYNC_TOKEN](const bilibili::HotsWeeklyVideoListResult& result, const std::string& label,
                      const std::string& reminder) {
            brls::sync([ASYNC_TOKEN, result, label, reminder]() {
                ASYNC_RELEASE
                this->onHotsWeeklyVideoList(result, label, reminder);
            });
        },
        [ASYNC_TOKEN](BILI_ERR) {
            brls::sync([ASYNC_TOKEN, error]() {
                ASYNC_RELEASE
                this->onError(error);
            });
        });
}

void HomeHotsWeeklyRequest::requestHotsWeeklyVideoListByIndex(size_t index) {
    if (index >= weeklyList.size()) return;
    this->requestHotsWeeklyVideoList(weeklyList[index].number);
}

std::vector<std::string> HomeHotsWeeklyRequest::getWeeklyList() {
    std::vector<std::string> res;
    if (weeklyList.empty()) {
        res.emplace_back("wiliwili/home/common/refresh"_i18n);
    }
    for (auto w : weeklyList) {
        res.emplace_back(w.name + "    " + w.subject);
    }
    return res;
}
