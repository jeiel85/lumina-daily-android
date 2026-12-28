package com.jeiel85.luminadaily

/** 화면에 쓰는 말. 네 언어가 모두 차 있지 않으면 컴파일되지 않는다. */
class Words(
    val note: String, val keep: String, val kept: String, val send: String, val shelf: String, val settings: String, val back: String,
    val today: String, val all: String, val noneKept: String, val drag: String, val remind: String, val remindAsk: String, val remindSet: String,
    val notNow: String, val off: String, val lang: String, val system: String, val large: String, val account: String, val signIn: String,
    val signInWhy: String, val signOut: String, val erase: String, val eraseAsk: String, val cancel: String, val privacy: String, val sources: String,
    val sourcesText: String, val old: String, val oldWhy: String, val failed: String, val denied: String, val sendAs: String, val version: String, val widget: String,
)

val WORDS = mapOf(
    "ko" to Words("해설", "간직하기", "간직함", "보내기", "지난 장", "설정", "뒤로", "오늘", "모두", "간직한 장이 없습니다", "빛을 끌어 보세요", "매일 알림",
        "매일 몇 시에 펼칠까요", "이 시각에 알림 받기", "나중에", "꺼짐", "언어", "기기 설정 따르기", "큰 글자", "계정", "Google로 로그인",
        "펼친 장과 간직한 장을 다른 기기에서도 이어 봅니다", "로그아웃", "계정과 기록 삭제", "서버에 있는 계정, 설정, 기록을 모두 지웁니다. 되돌릴 수 없습니다.", "취소", "개인정보처리방침", "글의 출처",
        "원문은 위키문헌과 프로젝트 구텐베르크에 공개된 판본과 대조했습니다. 번역과 해설은 루미나가 썼습니다. 글꼴은 Noto Serif(SIL Open Font License 1.1)입니다.",
        "예전 기록", "이전 버전에서 받은 글입니다. 출처를 확인하지 않은 글이 섞여 있습니다.", "연결하지 못했습니다. 잠시 뒤에 다시 시도해 주세요.", "알림이 꺼져 있습니다. 기기 설정에서 켤 수 있습니다.", "그림으로 보내기", "버전", "오늘의 장"),
    "en" to Words("Note", "Keep", "Kept", "Send", "Past pages", "Settings", "Back", "Today", "All", "No kept pages yet", "Drag the light", "Daily reminder",
        "When shall the page open each day?", "Remind me at this time", "Not now", "Off", "Language", "Same as device", "Larger text", "Account", "Sign in with Google",
        "Carry your pages to another device", "Sign out", "Delete account and records", "This erases your account, settings and records from the server. It cannot be undone.", "Cancel", "Privacy policy", "Sources",
        "Original texts were checked against public editions at Wikisource and Project Gutenberg. Translations and notes are by Lumina. Typeface: Noto Serif (SIL Open Font License 1.1).",
        "Earlier records", "Lines from previous versions. Some have no confirmed source.", "Could not connect. Please try again in a moment.", "Notifications are off. You can turn them on in device settings.", "Send as image", "Version", "Today's page"),
    "ja" to Words("解説", "しおり", "しおり済み", "送る", "これまでの頁", "設定", "戻る", "今日", "すべて", "しおりを挟んだ頁はありません", "光を動かしてみてください", "毎日の通知",
        "毎日何時に開きますか", "この時刻に通知する", "あとで", "オフ", "言語", "端末の設定に従う", "大きな文字", "アカウント", "Googleでログイン",
        "開いた頁としおりを別の端末でも続けられます", "ログアウト", "アカウントと記録を削除", "サーバーにあるアカウント、設定、記録をすべて消します。元に戻せません。", "キャンセル", "プライバシーポリシー", "出典について",
        "原文はウィキソースとプロジェクト・グーテンベルクの公開版と照合しました。訳と解説はルミナによるものです。書体はNoto Serif(SIL Open Font License 1.1)です。",
        "以前の記録", "以前の版で届いた言葉です。出典を確認していないものも含まれます。", "接続できませんでした。しばらくしてからもう一度お試しください。", "通知がオフです。端末の設定でオンにできます。", "画像で送る", "バージョン", "今日の頁"),
    "zh" to Words("注解", "收藏", "已收藏", "发送", "往日之页", "设置", "返回", "今天", "全部", "还没有收藏的页", "拖动光线试试", "每日提醒",
        "每天几点翻开", "在这个时间提醒我", "以后再说", "关闭", "语言", "跟随系统", "大字", "账号", "使用 Google 登录",
        "在其他设备上继续查看翻开和收藏的页", "退出登录", "删除账号和记录", "将从服务器删除账号、设置和全部记录，且无法恢复。", "取消", "隐私政策", "文本出处",
        "原文已与维基文库和古腾堡计划的公开版本核对。译文和注解由 Lumina 撰写。字体为 Noto Serif（SIL Open Font License 1.1）。",
        "以前的记录", "这些是旧版本推送的句子，其中一些未经核实出处。", "无法连接，请稍后再试。", "通知已关闭，可在系统设置中开启。", "以图片发送", "版本", "今日之页"),
)
