window.ART = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100"><rect width="100" height="100" fill="#0F3B44"/><rect y="62" width="100" height="38" fill="#0A2A31"/><path d="M0 70 Q25 64 50 70 T100 70 V100 H0Z" fill="#134a55"/><circle cx="64" cy="34" r="15" fill="#E9873A"/><path d="M64 0 V19" stroke="#E9DCC4" stroke-width=".6"/><path d="M14 58 h10 v-8 h6 v8 h8 v-14 h7 v14" fill="none" stroke="#E9DCC4" stroke-width="1.2"/></svg>`;
window.ART_URL = "data:image/svg+xml;utf8," + encodeURIComponent(window.ART);
window.Q = new URLSearchParams(location.search);
window.THEME = Q.get("theme") || "dark";
window.SCREEN = Q.get("screen") || "full";
document.documentElement.dataset.theme = THEME;
document.documentElement.dataset.screen = SCREEN;
window.fmt = s => Math.floor(s / 60) + ":" + String(Math.floor(s % 60)).padStart(2, "0");
window.playerBehind = () => `
<div class="behind">
  <div class="bh-top"><span>再生中</span><span>⋮</span></div>
  <img class="bh-art" src="${ART_URL}" alt="">
  <div class="bh-title">${DATA.track.title}</div>
  <div class="bh-artist">${DATA.track.artist}</div>
  <div class="bh-bar"><i style="width:${DATA.track.position / DATA.track.duration * 100}%"></i></div>
  <div class="bh-ctrl"><span>⏮</span><b>⏸</b><span>⏭</span></div>
</div>`;
window.BEHIND_CSS = `
.behind{position:absolute;inset:0;background:#1b1b1b;color:#eee;padding:56px 32px;font-family:system-ui,sans-serif;display:flex;flex-direction:column;align-items:center;gap:10px}
.bh-top{width:100%;display:flex;justify-content:space-between;font-size:14px;color:#aaa}
.bh-art{width:300px;height:300px;margin-top:24px;border-radius:4px}
.bh-title{font-size:20px;margin-top:16px;align-self:flex-start}
.bh-artist{font-size:15px;color:#aaa;align-self:flex-start}
.bh-bar{width:100%;height:3px;background:#444;margin-top:12px}.bh-bar i{display:block;height:100%;background:#ddd}
.bh-ctrl{display:flex;gap:48px;font-size:28px;margin-top:12px;align-items:center}.bh-ctrl b{font-size:44px}
.scrim{position:absolute;inset:0;background:rgba(0,0,0,.45)}
`;
