# Mytube — bản di động

[English](README.md) · **Tiếng Việt**

Ứng dụng Android, Android TV và iOS gốc cho [Local Mytube](https://github.com/kuteo-git/Mytube),
thư viện phim tự dựng chạy trên một máy Mac ở nhà.

Nó tồn tại để phát tiếng khi màn hình đã tắt, việc mà trình duyệt không làm được.
Trên máy tính thì web app vẫn tốt hơn và vẫn là bản chính; cái này để cầm điện
thoại đi quanh nhà — và, cùng một APK đó, xem trên TV bằng remote.

<p align="center">
  <img src="docs/screenshots/demo.gif" width="30%" alt="Cuộn feed trong khi miniplayer vẫn chạy, mở lên, phụ đề trên hình, bảng cài đặt, rồi thu lại" />
</p>
<p align="center">
  <em>Quay trên simulator iPhone 16e, bản v0.1.11. <a href="docs/screenshots/demo.mp4">Cùng đoạn đó, chất lượng đầy đủ.</a></em>
</p>

<p align="center">
  <img src="docs/screenshots/home.png" width="30%" alt="Trang chủ ở chip All: Bỏ lỡ, All, Gaming, Music và More ở trên, miniplayer vẫn chạy trên thanh tab nổi" />
  <img src="docs/screenshots/watch.png" width="30%" alt="Màn hình xem: nút điều khiển trên kính đè lên hình, tiêu đề đầy đủ, hàng kênh, mô tả và bình luận" />
  <img src="docs/screenshots/player-settings.png" width="30%" alt="Bảng cài đặt của trình phát: phụ đề, giọng Việt và tự phát" />
</p>
<p align="center">
  <img src="docs/screenshots/missed.png" width="30%" alt="Chip Bỏ lỡ: những gì các kênh đang theo dõi đã đăng trong một ngày qua mà chưa ai xem" />
  <img src="docs/screenshots/settings.png" width="30%" alt="Cài đặt: địa chỉ máy chủ, Plex, hồ sơ, playlist, kênh đăng ký, giọng đọc, âm thanh, ngôn ngữ, kính và mờ" />
</p>
<p align="center">
  <em>Simulator iPhone 16e, bản v0.3.15 (ảnh Bỏ lỡ từ bản trước).</em>
</p>

### Video ngắn

Clip TikTok vuốt từng cái, thành một tab cạnh Trang chủ, trên điện thoại và trên
TV. Mỗi hồ sơ chọn quốc gia, thể loại và theo dõi kênh; clip nào xem hết, clip nào
bỏ qua sẽ quyết định clip kế tiếp.

<p align="center">
  <img src="docs/screenshots/clips.jpg" width="30%" alt="Tab Video ngắn: clip phủ hết màn hình, tiêu đề ở trên, cột nút bên phải gồm Theo dõi, Thích, Không thích, Lưu, Chia sẻ và phụ đề, thời gian và thanh tua nằm trên thanh tab" />
  <img src="docs/screenshots/clips-menu.jpg" width="30%" alt="Menu phụ đề trên clip, nằm cạnh cột nút: thuyết minh kèm thanh kéo âm lượng của clip, phụ đề, và giọng dịch" />
  <img src="docs/screenshots/clips-saved.jpg" width="30%" alt="Clip đã lưu, lưới ảnh bìa ba cột" />
</p>
<p align="center">
  <img src="docs/screenshots/tv-clips-shelf.jpg" width="48%" alt="Trang chủ trên TV với kệ video ngắn: ảnh bìa dọc, ảnh đang chọn có viền trắng" />
  <img src="docs/screenshots/tv-clips.jpg" width="48%" alt="Một clip trên TV: dựng đứng ở giữa, tên kênh và tiêu đề bên trái, cột nút bên phải" />
</p>
<p align="center">
  <em>Simulator iPhone 16e và emulator Android TV, bản v0.3.34.</em>
</p>

### Phim

Thư viện Plex của cả nhà, thành một tab cạnh Trang chủ.

<p align="center">
  <img src="docs/screenshots/films.png" width="30%" alt="Tab Phim: All và bốn chip thể loại, Xem tiếp và Phim lẻ thành lưới poster ba cột" />
  <img src="docs/screenshots/film-movie.png" width="30%" alt="Trang một phim lẻ: Xem tiếp, điểm, tóm tắt, đạo diễn và diễn viên" />
  <img src="docs/screenshots/film-show.png" width="30%" alt="Trang một phim bộ: Xem tiếp tập kế, điểm, tóm tắt, chip các phần trên danh sách tập" />
</p>
<p align="center">
  <em>Simulator iPhone 16e, bản v0.3.15 (trang phim bộ bản v0.3.7).</em>
</p>

### Trên TV

Cùng một APK, chạy trên Android TV và Google TV, bố cục cho remote.

<p align="center">
  <img src="docs/screenshots/tv-home.jpg" width="48%" alt="Trang chủ trên TV: các kệ video dưới thanh rail hẹp, thẻ đang chọn nổi lên với viền trắng" />
  <img src="docs/screenshots/tv-player.jpg" width="48%" alt="Trình phát toàn màn hình khi hiện điều khiển: thanh tua, nút phát, phụ đề, thuyết minh, thích, lưu, và Tiếp theo dọc phía dưới" />
</p>
<p align="center">
  <img src="docs/screenshots/tv-menu.jpg" width="48%" alt="Giữ OK trên một thẻ để mở menu: Lưu vào playlist" />
  <img src="docs/screenshots/tv-search.jpg" width="48%" alt="Tìm kiếm với bàn phím trên màn hình và micro, kết quả bên phải" />
</p>
<p align="center">
  <em>Emulator Android TV, 1920×1080, bản v0.1.12.</em>
</p>
<p align="center">
  <img src="docs/screenshots/tv-films.jpg" width="48%" alt="Phim trên TV: kệ Phim lẻ lớn ở trên cùng, Phim bộ bên dưới" />
  <img src="docs/screenshots/tv-film.jpg" width="48%" alt="Trang một phim lẻ trên TV: ảnh nền bên phải, điểm, tóm tắt, Xem tiếp và Đánh dấu đã xem, diễn viên dọc phía dưới" />
</p>
<p align="center">
  <em>Emulator Android TV, 1920×1080, bản v0.3.7.</em>
</p>

## Nó làm được gì

- **Trang chủ**, một hàng chip cố định, vuốt để chuyển: **Bỏ lỡ** (những gì
  các kênh bạn theo dõi đã đăng trong một ngày qua mà chưa ai xem), All, Gaming,
  Music, và More (Tin tức, Trực tiếp và bảng xếp hạng nhạc của YouTube).
- **Không có nút Back trên điện thoại.** Vuốt sang phải ở bất kỳ đâu trên trang
  để quay lại, như Telegram; vuốt sang trái để mở lại trang vừa rời, như Slack,
  đúng chỗ đang đọc. Các tab cũng vuốt qua lại như chip: vuốt quá chip cuối của
  Trang chủ là sang Video ngắn, rồi Phim, rồi Lịch sử.
- **Màn hình xem**, đúng kiểu app YouTube: nút điều khiển trên nền kính đè lên
  hình, thanh tua chạy dọc mép dưới, bình luận chỉ đọc, và dải "tiếp theo" cũng
  chính là hàng chờ phát.
- **Playlist**, tạo và sửa ngay tại đây. Kệ "Đã lưu" là hàng đầu tiên trong cùng
  cái sheet mà nút dấu trang mở ra.
- **Video ngắn**, clip TikTok vuốt từng cái, theo quốc gia và thể loại mỗi hồ sơ
  chọn và các kênh hồ sơ đó theo dõi, có phụ đề và thuyết minh tiếng Việt. Có cả
  trên TV, kèm một kệ ảnh bìa ở trang chủ. Tắt được trong Cài đặt.
- **Một nút phụ đề** cho cả video và clip: thuyết minh, kèm thanh kéo để giảm âm
  lượng video khi giọng đang đọc, phụ đề, và giọng dịch.
- **Phụ đề**, nạp từ các tệp nằm cạnh video.
- **Thuyết minh tiếng Việt**: máy chủ đọc phụ đề, dịch và tổng hợp giọng; app này
  phát các đoạn tiếng đó đè lên video và hạ tiếng gốc xuống trong lúc đang nói.
  Hai mức, giọng đọc to bao nhiêu và video tụt xuống bao nhiêu dưới nó, là của
  người xem, và là hai con số riêng chứ không phải một cái nhân vào cái kia.
  Video vốn nói tiếng Việt thì mở ra với thuyết minh tắt, kể cả khi công tắc
  đang bật; bấm bật thì vẫn thuyết minh.
- **Phát nền**, mục trên màn hình khoá có ảnh và thanh tua kéo được, và một
  miniplayer đi theo qua mọi màn.
- **Tìm kiếm** thẳng từ YouTube, kèm video gợi ý của trang chủ khi chưa gõ gì
  hoặc không có kết quả. Mở một kết quả thì hàng trong catalogue được ghi trước,
  nên trình phát không bao giờ mở vào chỗ trống; bấm avatar thì mở kênh.
- **Phim**, lấy từ Plex của cả nhà qua gateway: Xem tiếp, mỗi thư viện một kệ,
  lưới "Xem tất cả" có ô lọc ở dưới. Phim lẻ phát ngay trên trang của nó (điểm,
  tóm tắt, diễn viên, track); trang phim bộ có các phần. Chất lượng, track
  tiếng, phụ đề và thuyết minh được nhớ theo từng phim trên từng máy; giữ một
  poster để đánh dấu đã xem, chưa xem, hoặc xoá (cả tệp, sau một hộp hỏi lại).
  Địa chỉ và token Plex đặt trong Cài đặt → Plex và do gateway giữ; không có
  Plex nào trả lời thì tab này không hiện.
- **Tiếng Anh và tiếng Việt**, chọn theo từng máy.
- **TV**, cùng một APK trên Android TV và Google TV: thanh rail thay cho thanh
  tab, trang chủ dạng kệ, trình phát toàn màn hình tua bằng D-pad có ảnh xem
  trước, Tiếp theo nằm dưới điều khiển, giữ OK để mở menu của thẻ, tìm kiếm với
  bàn phím trên màn hình và giọng nói, và câu hỏi *Ai đang xem* chỉ hỏi một lần,
  đổi trong Cài đặt. Có cả Phim: các kệ poster, trang phim lẻ và phim bộ bố cục
  cho remote, chất lượng và track tiếng trong bảng của trình phát, và Xem tiếp
  thì phát ngay.
- **Cast sang loa trong nhà**: loa **R1**, chạy
  [xiaozhi-android](https://github.com/kuteo-git/xiaozhi-android) và phát qua
  [xiaozhi-server](https://github.com/kuteo-git/robot-esp32), cùng các **loa
  Google Cast** (Chromecast built-in): Nest Audio, Nest Mini và các nhóm loa tạo
  trong Google Home. Máy chủ [Local Mytube](https://github.com/kuteo-git/Mytube)
  điều khiển loa, nên app không mang Cast SDK và không bao giờ tự nói chuyện với
  loa. Khi loa đang phát, màn xem video là remote của loa: phát, dừng, tua, chuyển
  bài, âm lượng (cả bằng nút âm lượng của điện thoại), hàng chờ sắp lại bằng cách
  kéo, và thuyết minh tiếng Việt do máy chủ trộn vào bài. Loa Nest có giọng sau
  vài giây; loa R1 có giọng khi cả video đã được thuyết minh xong. Mỗi hồ sơ cast
  riêng: đổi hồ sơ trên điện thoại thì loa của hồ sơ trước vẫn phát và không đi
  theo. Chỉ có tiếng: Chromecast cắm TV không nằm trong danh sách.

## Nó cần gì

Máy chủ. App này nói chuyện với gateway của Local Mytube trong wifi nhà và không
làm được gì nếu thiếu nó: không tài khoản, không đám mây, không bản sao thư viện
nào nằm trên điện thoại.

- **Chỉ trong wifi nhà.** Máy chủ chỉ chạy trong mạng LAN, HTTP trần, và
  `X-User-Id` là một header ai trong mạng cũng đặt được. Đó là lựa chọn có chủ ý
  cho một nhà năm người, và sẽ không thể biện minh ở bất kỳ đâu khác.
- **Chỉ phát trực tuyến.** Không tải gì về máy, nên phát nền chạy quanh nhà và
  không chạy trên đường đi làm.
- Địa chỉ máy chủ được **gõ tay** ở lần chạy đầu, như Home Assistant. mDNS chết
  trên router thường, còn địa chỉ của máy Mac thì do DHCP cấp.
- **Plex là tuỳ chọn.** Tab Phim cần một Plex Media Server mà gateway với tới
  được; app không bao giờ tự nói chuyện với Plex, và không có Plex thì nó vẫn là
  một app YouTube đủ đầy.

### Cài Plex

Cài đặt → Plex hỏi hai thứ. Máy chủ Mytube giữ cả hai (token nằm trong
`plex.json` ở thư mục config của nó, chỉ chủ máy đọc được) và chính nó nói chuyện với Plex, nên địa
chỉ là địa chỉ *máy chủ* gọi tới Plex, không phải của điện thoại.

1. **Địa chỉ**, kèm cổng của Plex là 32400:
   - Plex chạy cùng máy Mac với máy chủ Mytube: `http://127.0.0.1:32400`.
   - Plex ở máy khác: địa chỉ của máy đó trong mạng nhà, ví dụ
     `http://192.168.1.10:32400`. Nên đặt IP cố định cho máy đó trong router,
     không thì địa chỉ đổi là mất phim.
2. **Token** (`X-Plex-Token`), đăng nhập Plex Web bằng tài khoản chủ server:
   mở một phim bất kỳ → **⋯** → **Get Info** → **View XML**. Trang mở ra có
   token ở cuối địa chỉ, sau `X-Plex-Token=`. Chép phần phía sau tới hết. Bài
   hướng dẫn của Plex:
   [Finding an authentication token](https://support.plex.tv/articles/204059436-finding-an-authentication-token-x-plex-token/).

Bấm Lưu: máy chủ hỏi Plex trước rồi mới lưu, và trang báo rõ địa chỉ hay token
bị từ chối. Tab Phim hiện ra khi Plex trả lời. Muốn xoá phim từ app thì bật
**Allow media deletion** trong Plex Web → Settings → Library.

## Dựng thế nào

Kotlin Multiplatform với Compose Multiplatform. Mọi thứ dùng chung, trừ ba đường
nối: trình phát video, trình phát thuyết minh, và phiên phát nền.

```sh
source env.sh    # bộ công cụ nằm cạnh dự án, không nằm trong ~/.zshrc

./gradlew jvmTest \
          :composeApp:compileDebugKotlinAndroid \
          :composeApp:compileKotlinIosSimulatorArm64
```

Đó là lệnh kiểm tra, và nó ngắn hơn `./gradlew check` vì `check` phải link một
binary test của Kotlin/Native, việc đó cần Xcode đầy đủ. Nên phần **không** được
phủ là khâu link cho iOS và `iosSimulatorArm64Test`, ghi ra là chưa phủ thay vì
lặng lẽ bỏ qua.

- **Android**: `./gradlew :composeApp:assembleDebug`.
- **Android TV**: cùng APK đó. `tools/tv-install.sh <adb serial>` cài bản release
  đã ký và biên dịch trước luôn — cài kiểu sideload thì app chạy thông dịch cho
  đến lúc TV tự bảo trì ban đêm, và giật cho đến lúc đó.
- **iOS**: mở `iosApp/iosApp.xcodeproj`, dựng với SDK iOS 26. Framework Kotlin do
  một build phase biên dịch, và phase đó `source env.sh`. Thiếu dòng ấy thì bản
  dựng trong Xcode hỏng trong khi bản dựng ở terminal chạy tốt, đọc lên như một
  dự án lỗi.

## Nó được ghép ra sao

```
composeApp/src/
  commonMain/  domain · data · ui — toàn bộ ứng dụng
  androidMain/ Media3/ExoPlayer, MediaSessionService
  iosMain/     AVPlayer, AVAudioSession, MPNowPlayingInfoCenter
  jvmTest/     hai cái guard
```

Clean architecture, xét theo **chiều của phụ thuộc** chứ không phải theo số thư
mục: `domain` không import Ktor, không import serialization, không import
Compose. Hai guard trong `jvmTest` làm đỏ build khi điều đó không còn đúng, và cả
hai đã được chứng minh là biết đỏ: một dòng `import io.ktor` trong `domain`, và
một chuỗi `"Try again"` viết cứng trong màn hình.

Vài quyết định giải thích được phần lớn code:

- **Không dùng DI framework.** Constructor injection viết tay từ một composition
  root duy nhất. Service locator thiếu đăng ký thì hỏng lúc chạy, ngược hẳn với
  thói quen của dự án này là biến quy tắc thành lỗi biên dịch.
- **Từ điển là một interface, không phải tra khoá.** `Strings` khai báo mọi chữ
  hiển thị thành property, nên không thể tồn tại một bản dịch thiếu: thêm một
  property là mọi ngôn ngữ ngừng biên dịch cho tới khi được điền, và trình biên
  dịch gọi tên đúng cái field đó.
- **Không gì trong `domain` hay ViewModel được nullable; DTO thì có.** Dây thật
  sự có thể thiếu trường, nên sự vắng mặt được quyết định đúng một lần, ở mapper,
  và được đặt tên thay vì ngầm hiểu.
- **Không có Compose UI test.** Preview lo phần "màn hình trông thế nào", kể cả
  những trạng thái khó dựng trên máy thật, còn test ViewModel lo phần "nó làm
  gì".

`CLAUDE.md` là bản hiến chương: mọi quyết định trên đều được ghi ở đó kèm phép đo
đã dẫn tới nó, gồm cả những quyết định sau này hoá ra là sai.

## Tình trạng

Chạy trên cả Android và iOS. Phát nền, màn hình khoá và việc hạ tiếng khi thuyết
minh đều đã được nghe trên máy thật với màn hình tắt; ở đây không có gì được gọi
là xong chỉ vì nó biên dịch được.

Phim (từ v0.3.0 tới v0.3.7) chạy trên điện thoại, và từ v0.3.7 trên
Chromecast with Google TV của nhà.

Cast (v0.1.18) đã dùng trên loa R1 và loa Nest trong nhà. Thuyết minh trên loa là
phần mới nhất, mới được đo trên máy chủ, chưa được nghe thử trong phòng.

Lớp kính là chất liệu của riêng app chứ không phải của hệ điều hành. Các tấm kính
lấy mẫu thứ nằm sau chúng và bẻ sáng ở viền, còn các nút đè lên video thì do
SwiftUI vẽ trên iOS 26, vì video là cái nền duy nhất mà Compose không lấy mẫu
được.

## Giấy phép

Chưa có. Đây là dự án của một nhà, công khai để đọc được.
