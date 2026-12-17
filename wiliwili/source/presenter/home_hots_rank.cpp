//
// Created by fang on 2022/7/10.
//

#include <borealis/core/thread.hpp>
#include "bilibili.h"
#include "presenter/home_hots_rank.hpp"

std::vector<std::string> HomeHotsRankRequest::getRankList() {
    std::vector<std::string> res;
    for (auto it : rankList) {
        res.push_back(it.key);
    }
    return res;
}

void HomeHotsRankRequest::requestData(size_t index) {
    if (index >= rankList.size()) return;
    const auto &item = rankList[index];
    if (item.type == RankType::PGC) {
        this->requestHotsRankPGCVideoList(item.id);
    } else {
        this->requestHotsRankVideoList(item.id, item.extra);
    }
}

void HomeHotsRankRequest::requestHotsRankVideoList(const int rid, const std::string& type) {
    ASYNC_RETAIN
    BILI::get_hots_rank(
        rid, type,
        [ASYNC_TOKEN](auto result, auto note) {
            brls::sync([ASYNC_TOKEN, result, note]() {
                ASYNC_RELEASE
                this->onHotsRankList(result, note);
            });
        },
        [ASYNC_TOKEN](BILI_ERR) {
            brls::sync([ASYNC_TOKEN, error]() {
                ASYNC_RELEASE
                this->onError(error);
            });
        });
}

void HomeHotsRankRequest::requestHotsRankPGCVideoList(const int season_type, const int day) {
    ASYNC_RETAIN
    BILI::get_hots_rank_pgc(
        season_type, day,
        [ASYNC_TOKEN](auto result, auto explain) {
            brls::sync([ASYNC_TOKEN, result, explain]() {
                ASYNC_RELEASE
                this->onHotsRankPGCList(result, explain);
            });
        },
        [ASYNC_TOKEN](BILI_ERR) {
            brls::sync([ASYNC_TOKEN, error]() {
                ASYNC_RELEASE
                this->onError(error);
            });
        });
}