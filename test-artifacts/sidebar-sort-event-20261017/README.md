側欄整理目標修正（未發布）

已重現：VT0.1.31+Remnant0.2.31，點擊事件位於側欄但MouseHandler快取在玩家格時，舊版送出玩家格整理請求。修正使用scoped原始事件座標，保留VT自訂binding、keyboard與Observer保護；try/finally清除事件context。

驗證：舊版baseline實際exit1；修正版有/無VT原生client suite均exit0，涵蓋inventory/crafting側欄請求目標、存回背包及玩家物品欄不變；2unit通過；既有scoped3JVM ownerUI相容性exit0，保留account-admission排除fixture，非本次新輸入案例專用relay。獨立程式及原生截圖審查無blocker。

正式Remnant0.2.31JAR未改動；附檔僅本機測試候選。尚未合併／發布。
