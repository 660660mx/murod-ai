import { soundEngine } from './audio.js';
import { HandTracker } from './handTracker.js';
import { VideoLink } from './videoLink.js';
import { APK, wsUrl, havola, ilovaniUla } from './ilova.js';
import { SocialUI, h, setAv } from './social.js';
import { Arena3D, TIERS } from './arena3d.js';
import * as THREE from 'three';

const Physics = window.PingPongPhysics;
const { Bot } = window.PingPongBot;
const MIND_KEY = 'stol_tennisi_ai_v1';
const loadMind = () => { try { return JSON.parse(localStorage.getItem(MIND_KEY)); } catch { return null; } };
const saveMind = (m) => { try { localStorage.setItem(MIND_KEY, JSON.stringify(m.data())); } catch {} };

const STORAGE_KEY = 'stol_tennisi_prefs_v1';
const AVATAR_PALETTE = ['#0ea5e9', '#10b981', '#f97316', '#e11d48', '#eab308', '#06b6d4'];

function loadPrefs() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (raw) return { ...DEFAULTS(), ...JSON.parse(raw) };
  } catch {}
  return DEFAULTS();
}

function DEFAULTS() {
  return {
    name: `Tenischi-${Math.floor(100 + Math.random() * 899)}`,
    avatarColor: AVATAR_PALETTE[Math.floor(Math.random() * AVATAR_PALETTE.length)],
    paddleColor: '#d21f35',
    sensitivity: 1.15,
    smoothing: 'balanced',
    mirror: true,
    ballOrange: false,
    muted: false,
    botDifficulty: 'medium',
    assistMode: 'comfort',
    quality: 'auto',
    vibro: true,
  };
}

function savePrefs(prefs) {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(prefs));
  } catch {}
}

class TableTennisApp {
  constructor() {
    this.prefs = loadPrefs();
    this.el = this.queryElements();

    this.arena = new Arena3D(this.el.arenaContainer);
    this.arena.setPaddleColor(this.prefs.paddleColor);
    this.arena.setBallColor(this.prefs.ballOrange);
    soundEngine.setMuted(this.prefs.muted);

    this.arena.onStep = (p, v) => soundEngine.step(p, v);
    this.arena.ready?.then(() => { this.el.loadingBar?.classList.add('hidden'); this.arena.setPaddleColor(this.prefs.paddleColor); });
    this.applyQuality();
    this.frameTimes = [];
    this.tierGood = 0;

    this.tracker = new HandTracker({
      videoEl: this.el.webcamVideo,
      overlayCanvas: this.el.handOverlay,
      onStatusChange: (ev) => this.handleCameraStatus(ev),
    });
    this.tracker.setSensitivity(this.prefs.sensitivity);
    this.tracker.setSmoothing(this.prefs.smoothing);
    this.tracker.setMirror(this.prefs.mirror);

    this.link = new VideoLink({
      send: (o) => this.wsSend(o),
      sendBin: (b) => { if (this.ws && this.ws.readyState === 1) this.ws.send(b); },
      canSend: () => !!this.ws && this.ws.readyState === 1 && this.ws.bufferedAmount < 60000,
      video: this.el.webcamVideo,
      hand: () => this.tracker.handInImage(),
    });

    // Runtime state
    this.appView = 'lobby'; // 'lobby' | 'playing'
    this.gameMode = 'bot';  // 'bot' | 'online'
    this.botState = null;

    // Online state
    this.ws = null;
    this.wsConnected = false;
    this.selfId = null;
    this.lobbyPlayers = [];
    this.searchingMatch = false;
    this.activeInviteId = null;
    this.waitingRoomCode = null;
    this.onlineMatch = null; // { roomId, side, opponent, state, lastPacketAt, prevBall, currBall }
    this.lastSentPaddleAt = 0;
    this.pendingRoomFromUrl = new URLSearchParams(window.location.search).get('room');

    this.lastPhase = null;
    this.lastScoreKey = '';
    this.bannerTimer = null;
    this.toastTimer = null;
    this.reactionTimer = null;

    this.social = new SocialUI(this);
    this.bindUI();
    this.syncPrefsToUI();
    this.connectWebSocket();
    ilovaniUla({ orqaga: () => this.goBack(), havolaKeldi: (q) => this.openLink(q), faol: (on) => this.setActive(on) });
    if (APK) setTimeout(() => { if (!this.wsConnected) this.showToast(navigator.onLine ? 'Server uyg‘onyapti, 1 daqiqagacha. Hozircha bot bilan o‘ynang.' : 'Internet yo‘q. Bot bilan o‘ynasa bo‘ladi.'); }, 5000);

    this.lastFrameMs = performance.now();
    requestAnimationFrame((t) => this.frameLoop(t));
  }

  queryElements() {
    const id = (s) => document.getElementById(s);
    return {
      arenaContainer: id('arena-container'),
      webcamVideo: id('webcam-video'),
      handOverlay: id('hand-overlay'),
      camPlaceholder: id('cam-placeholder'),
      camPip: id('cam-pip'),
      pipStatusDot: id('pip-status-dot'),
      pipStatusText: id('pip-status-text'),
      pipFpsLabel: id('pip-fps-label'),
      pipHandLabel: id('pip-hand-label'),
      camBtnDot: id('cam-btn-dot'),
      camBtnLabel: id('cam-btn-label'),

      hudP1Name: id('hud-p1-name'),
      hudP2Name: id('hud-p2-name'),
      hudP1Score: id('hud-p1-score'),
      hudP2Score: id('hud-p2-score'),
      hudP1Chip: id('hud-p1-chip'),
      hudP2Chip: id('hud-p2-chip'),
      serveDotP1: id('serve-dot-p1'),
      serveDotP2: id('serve-dot-p2'),
      hudMatchMeta: id('hud-match-meta'),
      hudPingBadge: id('hud-ping-badge'),

      btnHudCamera: id('btn-hud-camera'),
      btnHudSettings: id('btn-hud-settings'),
      btnHudVideo: id('btn-hud-video'),
      chkHideOpp: id('chk-hide-opp'),
      btnHudLobby: id('btn-hud-lobby'),
      btnCalibrate: id('btn-calibrate'),
      btnPipCollapse: id('btn-pip-collapse'),
      btnPipStartCam: id('btn-pip-start-cam'),

      pointBanner: id('point-banner'),
      pointBannerTitle: id('point-banner-title'),
      pointBannerSub: id('point-banner-sub'),
      reactionToast: id('reaction-toast'),
      matchFooter: id('match-footer'),
      servePrompt: id('serve-prompt'),
      servePromptText: id('serve-prompt-text'),
      btnQuickServe: id('btn-quick-serve'),
      reactionBar: id('reaction-bar'),

      lobbyOverlay: id('lobby-overlay'),
      btnResumeGame: id('btn-resume-game'),
      inputPlayerName: id('input-player-name'),
      lobbyPaddleSwatches: id('lobby-paddle-swatches'),
      lobbyCamStatus: id('lobby-cam-status'),
      btnLobbyCamera: id('btn-lobby-camera'),
      btnLobbyCalibrate: id('btn-lobby-calibrate'),
      cameraErrorBox: id('camera-error-box'),

      botDiffGroup: id('bot-diff-group'),
      assistModeGroup: id('assist-mode-group'),
      btnPlayBot: id('btn-play-bot'),

      btnCreateRoom: id('btn-create-room'),
      inputRoomCode: id('input-room-code'),
      btnJoinRoom: id('btn-join-room'),
      waitingRoomBox: id('waiting-room-box'),
      waitingRoomCode: id('waiting-room-code'),
      btnCopyRoomLink: id('btn-copy-room-link'),
      btnCancelRoom: id('btn-cancel-room'),

      onlineCountLabel: id('online-count-label'),
      btnQuickMatch: id('btn-quick-match'),
      inputPlayerSearch: id('input-player-search'),
      onlinePlayersList: id('online-players-list'),

      inviteToast: id('invite-toast'),
      inviteToastTitle: id('invite-toast-title'),
      inviteToastDesc: id('invite-toast-desc'),
      inviteToastActions: id('invite-toast-actions'),

      matchOverModal: id('match-over-modal'),
      matchOverBadge: id('match-over-badge'),
      matchOverTitle: id('match-over-title'),
      finalP1Name: id('final-p1-name'),
      finalP2Name: id('final-p2-name'),
      finalP1Score: id('final-p1-score'),
      finalP2Score: id('final-p2-score'),
      matchOverNote: id('match-over-note'),
      btnRematch: id('btn-rematch'),
      btnBackLobby: id('btn-back-lobby'),

      settingsModal: id('settings-modal'),
      btnCloseSettings: id('btn-close-settings'),
      rangeSensitivity: id('range-sensitivity'),
      valSensitivity: id('val-sensitivity'),
      selectSmoothing: id('select-smoothing'),
      chkMirror: id('chk-mirror'),
      chkBallOrange: id('chk-ball-orange'),
      chkMuted: id('chk-muted'),
      chkVibro: id('chk-vibro'),
      searchBox: id('search-box'),
      selectQuality: id('select-quality'),
      loadingBar: id('loading-bar'),
      perfLabel: id('perf-label'),
      globalToast: id('global-toast'),
    };
  }

  bindUI() {
    // Pointer fallback on 3D canvas
    const handlePointer = (e) => {
      const rect = this.el.arenaContainer.getBoundingClientRect();
      this.tracker.updatePointer(e.clientX, e.clientY, rect);
    };
    this.el.arenaContainer.addEventListener('pointermove', handlePointer);
    this.el.arenaContainer.addEventListener('pointerdown', (e) => {
      soundEngine.init();
      handlePointer(e);
    });

    // Keyboard shortcuts
    window.addEventListener('keydown', (e) => {
      if (e.target && (e.target.tagName === 'INPUT' || e.target.tagName === 'SELECT')) return;
      if (e.code === 'Space') {
        e.preventDefault();
        this.requestServe();
      } else if (e.key === 'c' || e.key === 'C') {
        this.calibrateCamera();
      } else if (e.key === 'Escape') {
        if (!this.el.settingsModal.classList.contains('hidden')) {
          this.el.settingsModal.classList.add('hidden');
        } else if (this.appView === 'playing') {
          this.openLobby(true);
        }
      }
    });

    // Camera toggles
    const toggleCamera = async () => {
      soundEngine.init();
      if (this.tracker.cameraReady) {
        this.tracker.stopCamera();
      } else {
        await this.tracker.startCamera();
      }
    };
    this.el.btnHudCamera.addEventListener('click', toggleCamera);
    this.el.btnLobbyCamera.addEventListener('click', toggleCamera);
    this.el.btnPipStartCam.addEventListener('click', toggleCamera);

    this.el.btnCalibrate.addEventListener('click', () => this.calibrateCamera());
    this.el.btnLobbyCalibrate.addEventListener('click', () => this.calibrateCamera());

    this.el.btnPipCollapse.addEventListener('click', () => {
      this.el.camPip.classList.toggle('collapsed');
      this.el.btnPipCollapse.textContent = this.el.camPip.classList.contains('collapsed') ? '+' : '_';
    });

    // Profile name & paddle color
    this.el.inputPlayerName.addEventListener('change', () => {
      const val = this.el.inputPlayerName.value.trim().slice(0, 22);
      if (val && val !== this.prefs.name) this.social.say('profile', { name: val });
    });

    this.el.chkVibro.addEventListener('change', () => {
      this.prefs.vibro = this.el.chkVibro.checked;
      savePrefs(this.prefs);
    });

    // Bot options & play
    this.el.botDiffGroup.addEventListener('click', (e) => {
      const btn = e.target.closest('.seg-btn');
      if (!btn) return;
      this.prefs.botDifficulty = btn.dataset.diff;
      savePrefs(this.prefs);
      this.el.botDiffGroup.querySelectorAll('.seg-btn').forEach((b) => b.classList.toggle('active', b === btn));
    });

    this.el.assistModeGroup.addEventListener('click', (e) => {
      const btn = e.target.closest('.seg-btn');
      if (!btn) return;
      this.prefs.assistMode = btn.dataset.assist;
      savePrefs(this.prefs);
      this.el.assistModeGroup.querySelectorAll('.seg-btn').forEach((b) => b.classList.toggle('active', b === btn));
    });

    this.el.btnPlayBot.addEventListener('click', () => {
      soundEngine.init();
      this.startBotMatch();
    });

    // Room creation & join
    this.el.btnCreateRoom.addEventListener('click', () => {
      soundEngine.init();
      if (!this.wsConnected) {
        this.showToast("Server bilan aloqa yo'q, qayta ulanilmoqda...");
        return;
      }
      const o = this.social.make;
      this.wsSend({ type: 'create_room', winScore: o.score, fee: o.fee, assistMode: o.assist, private: document.getElementById('chk-private').checked });
    });

    this.el.btnJoinRoom.addEventListener('click', () => {
      const code = this.el.inputRoomCode.value.trim().toUpperCase();
      if (!code) {
        this.showToast('Xona kodini kiriting');
        return;
      }
      this.wsSend({ type: 'join_room', code });
    });

    this.el.btnCopyRoomLink.addEventListener('click', async () => {
      if (!this.waitingRoomCode) return;
      const url = havola(`?room=${this.waitingRoomCode}`);
      this.social.share(`Stol tennisi o‘ynaymiz! Xona kodi: ${this.waitingRoomCode}`, url);
    });

    this.el.btnCancelRoom.addEventListener('click', () => {
      this.waitingRoomCode = null;
      this.el.waitingRoomBox.classList.add('hidden');
      this.wsSend({ type: 'cancel_room' });
    });

    // Quick matchmaking & search
    this.el.btnQuickMatch.addEventListener('click', () => {
      soundEngine.init();
      if (!this.wsConnected) {
        this.showToast("Serverga ulanib bo'lmadi.");
        return;
      }
      this.searchingMatch = true;
      this.searchAt = Date.now();
      this.wsSend({ type: 'find_match' });
      this.updateQuickMatchButton();
    });

    this.el.inputPlayerSearch.addEventListener('input', () => this.renderOnlinePlayers());

    // HUD & Match Controls
    this.el.btnHudVideo.addEventListener('click', () => {
      if (this.link.on) this.setVideo(false);
      else this.askVideo(true);
    });
    this.el.btnHudLobby.addEventListener('click', () => {
      if (this.appView === 'playing') {
        this.openLobby(true);
      } else {
        this.el.lobbyOverlay.classList.remove('hidden');
      }
      this.social.go('home');
    });

    this.el.btnResumeGame.addEventListener('click', () => {
      this.el.lobbyOverlay.classList.add('hidden');
      this.appView = 'playing';
    });

    this.el.btnQuickServe.addEventListener('click', () => this.requestServe());

    this.el.reactionBar.addEventListener('click', (e) => {
      const btn = e.target.closest('.react-btn');
      if (!btn || this.gameMode !== 'online') return;
      this.wsSend({ type: 'reaction', text: btn.dataset.react });
      this.showToast(`Yuborildi: ${btn.dataset.react}`);
    });

    // Match over buttons
    this.el.btnRematch.addEventListener('click', () => {
      if (this.gameMode === 'bot') {
        this.el.matchOverModal.classList.add('hidden');
        if (this.afterBot) this.afterBot.act();
        else this.startBotMatch();
      } else if (this.onlineMatch) {
        this.wsSend({ type: 'rematch_request' });
        this.el.btnRematch.disabled = true;
        this.el.btnRematch.textContent = 'Raqib javobi kutilmoqda...';
      }
    });

    this.el.btnBackLobby.addEventListener('click', () => {
      this.el.matchOverModal.classList.add('hidden');
      if (this.gameMode === 'online' && this.onlineMatch) {
        this.wsSend({ type: 'leave_match' });
        this.onlineMatch = null;
        this.stopOnline();
      }
      this.botState = null;
      this.openLobby(false);
    });

    // Settings Modal
    this.el.btnHudSettings.addEventListener('click', () => {
      this.el.settingsModal.classList.remove('hidden');
    });
    this.el.btnCloseSettings.addEventListener('click', () => {
      this.el.settingsModal.classList.add('hidden');
    });

    this.el.rangeSensitivity.addEventListener('input', () => {
      const val = Number(this.el.rangeSensitivity.value);
      this.prefs.sensitivity = val;
      this.el.valSensitivity.textContent = `${val.toFixed(2)}x`;
      this.tracker.setSensitivity(val);
      savePrefs(this.prefs);
    });

    this.el.selectQuality.addEventListener('change', () => {
      this.prefs.quality = this.el.selectQuality.value;
      savePrefs(this.prefs);
      this.applyQuality();
    });

    this.el.selectSmoothing.addEventListener('change', () => {
      this.prefs.smoothing = this.el.selectSmoothing.value;
      this.tracker.setSmoothing(this.prefs.smoothing);
      savePrefs(this.prefs);
    });

    this.el.chkMirror.addEventListener('change', () => {
      this.prefs.mirror = this.el.chkMirror.checked;
      this.tracker.setMirror(this.prefs.mirror);
      savePrefs(this.prefs);
    });

    this.el.chkBallOrange.addEventListener('change', () => {
      this.prefs.ballOrange = this.el.chkBallOrange.checked;
      this.arena.setBallColor(this.prefs.ballOrange);
      savePrefs(this.prefs);
    });

    this.el.chkMuted.addEventListener('change', () => {
      this.prefs.muted = this.el.chkMuted.checked;
      soundEngine.setMuted(this.prefs.muted);
      savePrefs(this.prefs);
    });
  }

  syncPrefsToUI() {
    this.el.inputPlayerName.value = this.prefs.name;
    this.el.hudP1Name.textContent = this.prefs.name;
    this.el.hudP1Chip.style.background = this.prefs.paddleColor;

    this.el.botDiffGroup.querySelectorAll('.seg-btn').forEach((b) => {
      b.classList.toggle('active', b.dataset.diff === this.prefs.botDifficulty);
    });
    this.el.assistModeGroup.querySelectorAll('.seg-btn').forEach((b) => {
      b.classList.toggle('active', b.dataset.assist === this.prefs.assistMode);
    });

    this.el.rangeSensitivity.value = String(this.prefs.sensitivity);
    this.el.valSensitivity.textContent = `${Number(this.prefs.sensitivity).toFixed(2)}x`;
    this.el.selectSmoothing.value = this.prefs.smoothing;
    this.el.selectQuality.value = this.prefs.quality;
    this.el.chkMirror.checked = !!this.prefs.mirror;
    this.el.chkBallOrange.checked = !!this.prefs.ballOrange;
    this.el.chkMuted.checked = !!this.prefs.muted;
    this.el.chkVibro.checked = this.prefs.vibro !== false;
  }

  applyQuality() {
    const q = this.prefs.quality;
    if (q !== 'auto') this.arena.setTier(Number(q));
  }

  /** Kadr vaqti yomonlashsa grafika darrov yengillashadi, yaxshilansa asta-sekin ko'tariladi */
  govern(ms, nowMs) {
    if (document.hidden || ms > 250) return;
    const f = this.frameTimes;
    f.push(ms);
    if (f.length < 90) return;
    const a = [...f].sort((x, y) => x - y);
    const p50 = a[45], p90 = a[81];
    f.length = 0;
    this.fps = Math.round(1000 / p50);
    if (this.el.perfLabel) this.el.perfLabel.textContent = `${this.fps} kadr/s • ${TIERS[this.arena.tier].name}${this.tracker.cameraReady ? ` • qo'l AI ${Math.round(this.tracker.infer)} ms, kechikish ${Math.round(this.tracker.latency)} ms` : ''}`;
    if (this.tracker.cameraReady && this.tracker.infer > 45) this.tracker.size = Math.max(256, this.tracker.size - 64);
    if (this.prefs.quality !== 'auto' || !this.arena.peopleReady) return;
    if (p90 > 27 && this.arena.tier > 0) {
      if (nowMs - (this.raisedAt || -1e9) < 15000) this.tierNeed = Math.min(60, (this.tierNeed || 6) * 3);
      this.arena.setTier(this.arena.tier - 1);
      this.tierGood = 0;
    } else if (p90 < 17.8) {
      if (++this.tierGood >= (this.tierNeed || 6) && this.arena.tier < TIERS.length - 1 && this.appView !== 'playing') {
        this.arena.setTier(this.arena.tier + 1);
        this.raisedAt = nowMs;
        this.tierGood = 0;
      }
    } else this.tierGood = 0;
  }

  /** O'yin paytida ekran o'chib qolmasin va to'liq ekran bo'lsin */
  async enterPlayScreen() {
    try { this.wake = await navigator.wakeLock?.request('screen'); } catch {}
    try { if (!APK && matchMedia('(pointer:coarse)').matches && !document.fullscreenElement) await document.documentElement.requestFullscreen?.({ navigationUI: 'hide' }); } catch {}
  }

  calibrateCamera() {
    const ok = this.tracker.calibrateCenter();
    if (ok) {
      this.showToast("Qo'l markazi muvaffaqiyatli moslandi!");
    } else {
      this.showToast("Markazlash uchun avval kameraga qo'lingizni ko'rsating.");
    }
  }

  handleCameraStatus(ev) {
    if (ev.type === 'loading') {
      this.el.cameraErrorBox.classList.add('hidden');
      this.el.pipStatusDot.className = 'status-dot warn';
      this.el.pipStatusText.textContent = 'Yuklanmoqda...';
      this.el.lobbyCamStatus.textContent = ev.message;
      this.el.btnLobbyCamera.disabled = true;
      this.el.btnPipStartCam.disabled = true;
    } else if (ev.type === 'ready') {
      this.el.camPip.classList.remove('cam-off');
      if (this.onlineMatch && !this.link.on) this.askVideo();
      this.el.cameraErrorBox.classList.add('hidden');
      this.el.camPlaceholder.classList.add('hidden');
      this.el.pipStatusDot.className = 'status-dot online';
      this.el.camBtnDot.className = 'status-dot online';
      this.el.camBtnLabel.textContent = 'Kamera: ON';
      this.el.pipStatusText.textContent = "Kamera faol (Qo'l)";
      this.el.lobbyCamStatus.textContent = "Hozir: Kamera qo'l kuzatuvi faol";
      this.el.btnLobbyCamera.disabled = false;
      this.el.btnPipStartCam.disabled = false;
      this.el.btnLobbyCamera.textContent = "Kamerani o'chirish";
      this.sendProfileUpdate();
      this.showToast("Kamera ulandi! Qo'lingizni ekran oldida ushlang.");
    } else if (ev.type === 'stopped') {
      this.el.camPip.classList.add('cam-off');
      if (this.link.on) this.setVideo(false);
      this.el.camPlaceholder.classList.remove('hidden');
      this.el.pipStatusDot.className = 'status-dot';
      this.el.camBtnDot.className = 'status-dot';
      this.el.camBtnLabel.textContent = 'Kamera';
      this.el.pipStatusText.textContent = 'Kamera o‘chiq';
      this.el.lobbyCamStatus.textContent = 'Hozir: Barmoq / sichqoncha';
      this.el.btnLobbyCamera.disabled = false;
      this.el.btnPipStartCam.disabled = false;
      this.el.btnLobbyCamera.textContent = 'Kamerani yoqish';
      this.el.pipFpsLabel.textContent = 'Kuzatuv: Tayyor';
      this.el.pipHandLabel.textContent = 'Barmoq / sichqoncha';
      this.sendProfileUpdate();
    } else if (ev.type === 'error') {
      this.el.camPlaceholder.classList.remove('hidden');
      this.el.btnLobbyCamera.disabled = false;
      this.el.btnPipStartCam.disabled = false;
      this.el.btnLobbyCamera.textContent = 'Kamerani yoqish';
      this.el.cameraErrorBox.textContent = ev.message;
      this.el.cameraErrorBox.classList.remove('hidden');
      this.showToast(ev.message);
    }
  }

  // --- WebSocket & Multiplayer ---
  connectWebSocket() {
    const url = wsUrl();
    try {
      this.ws = new WebSocket(url);
    } catch {
      return;
    }

    this.ws.binaryType = 'blob';
    this.ws.addEventListener('open', () => {
      this.wsConnected = true; this.wsTry = 0;
      const token = this.savedToken();
      if (token) this.wsSend({ type: 'resume', token });
      this.social.login();
      this.sendProfileUpdate();
      this.startPingLoop();
      if (this.pendingRoomFromUrl) {
        const code = this.pendingRoomFromUrl.trim().toUpperCase();
        this.pendingRoomFromUrl = null;
        this.wsSend({ type: 'join_room', code });
      }
    });

    this.ws.addEventListener('message', (event) => {
      if (event.data instanceof Blob) { this.link.peerFrame(event.data); return; }
      let msg;
      try {
        msg = JSON.parse(event.data);
      } catch {
        return;
      }
      this.handleServerMessage(msg);
    });

    this.ws.addEventListener('close', () => {
      this.wsConnected = false;
      this.el.onlineCountLabel.textContent = 'Qayta ulanilmoqda...';
      this.el.hudPingBadge.textContent = '-- ms';
      this.link.end();
      if (this.onlineMatch) this.showToast('Aloqa uzildi, qayta ulanyapman...');
      this.wsTry = (this.wsTry || 0) + 1; setTimeout(() => this.connectWebSocket(), this.wsTry > 20 ? 5000 : 1200);
    });
  }

  savedToken() {
    try { return sessionStorage.getItem('stol_tennisi_token'); } catch { return this._token || null; }
  }

  /** Faqat onlayn o'yin davomida saqlanadi: sahifa yangilansa ham o'yinga qaytish uchun */
  keepToken(on) {
    try { if (on && this._token) sessionStorage.setItem('stol_tennisi_token', this._token); else sessionStorage.removeItem('stol_tennisi_token'); } catch {}
  }

  /** Raqibga video faqat shu yerda, har bir o'yinda alohida ruxsat bilan yoqiladi */
  askVideo(byButton = false) {
    if (!this.onlineMatch) return;
    if (!this.tracker.cameraReady) {
      if (byButton) this.showToast('Avval kamerani yoqing.');
      return;
    }
    this.showInviteToast({
      title: 'Raqib sizni ko‘rsinmi?',
      desc: `${this.onlineMatch.opponent.name} faqat sizni ko‘radi. Xonangiz telefonning o‘zida kesib tashlanadi, ovoz yuborilmaydi. Istalgan payt o‘chirasiz.`,
      buttons: [
        { label: 'Yo‘q, 3D odam', cls: 'btn-ghost btn-sm', onClick: () => { this.hideInviteToast(); this.setVideo(false); } },
        { label: 'Ha, ko‘rsin', cls: 'btn-primary btn-sm', onClick: () => { this.hideInviteToast(); this.setVideo(true); } },
      ],
    });
  }

  setVideo(on) {
    this.link.setOn(on && !!this.onlineMatch && this.tracker.cameraReady);
    this.el.btnHudVideo.textContent = this.link.on ? 'Video: yoniq' : 'Video: o‘chiq';
    this.el.btnHudVideo.classList.toggle('live', this.link.on);
  }

  wsSend(obj) {
    if (this.ws && this.ws.readyState === 1) {
      this.ws.send(JSON.stringify(obj));
    }
  }

  sendProfileUpdate() {
    this.wsSend({
      type: 'hello',
      name: this.prefs.name,
      avatarColor: this.prefs.avatarColor,
      paddleColor: this.prefs.paddleColor,
      controlMode: this.tracker.cameraReady ? 'camera' : 'mouse',
    });
  }

  startPingLoop() {
    clearInterval(this._pingTimer);
    this._pingTimer = setInterval(() => {
      if (this.wsConnected) {
        this.wsSend({ type: 'ping_req', t: Date.now(), rtt: this._lastRtt || 20 });
      }
    }, 2500);
  }

  handleServerMessage(msg) {
    if (this.social.handle(msg)) return;
    switch (msg.type) {
      case 'welcome':
        this.selfId = msg.self.id;
        this._token = msg.token || this._token;
        if (APK && msg.proto > window.Catalog.PROTO && !this.oldApk) { this.oldApk = true; this.showToast('Ilovaning yangi versiyasi chiqdi. Yangi APK ni o‘rnating.'); }
        break;

      case 'ping_res': {
        const rtt = Math.max(1, Date.now() - msg.t);
        this._lastRtt = rtt;
        if (this.gameMode === 'online' && this.onlineMatch) this.el.hudPingBadge.textContent = `${rtt} ms`;
        break;
      }

      case 'lobby_state':
        this.lobbyPlayers = msg.players || [];
        this.el.onlineCountLabel.textContent = `Onlayn: ${msg.onlineCount} kishi · hozir ${msg.activeMatches} ta o‘yin`;
        this.social.lobby(msg);
        this.renderOnlinePlayers();
        break;

      case 'room_created':
        this.waitingRoomCode = msg.code;
        this.el.waitingRoomCode.textContent = msg.code;
        this.el.waitingRoomBox.classList.remove('hidden');
        document.getElementById('wait-sub').textContent = `${msg.winScore} ochkogacha${msg.fee ? `, kirish ${msg.fee} tanga` : ''}. ${msg.private ? 'Kodni yoki havolani do‘stingizga yuboring.' : 'O‘yin «Ochiq» ro‘yxatida ham ko‘rinib turibdi.'}`;
        break;

      case 'invite_sent':
        this.activeInviteId = msg.inviteId;
        this.showInviteToast({
          title: 'Taklif yuborildi',
          desc: `${msg.to.name} javobi kutilmoqda (30 soniya)...`,
          buttons: [
            {
              label: 'Bekor qilish',
              cls: 'btn-ghost btn-sm',
              onClick: () => {
                this.wsSend({ type: 'cancel_invite', inviteId: msg.inviteId });
                this.hideInviteToast();
              },
            },
          ],
        });
        break;

      case 'invite_received':
        this.activeInviteId = msg.inviteId;
        soundEngine.chime();
        this.showInviteToast({
          title: "Yangi o'yin taklifi!",
          desc: `${msg.from.name} sizni ${msg.winScore} ochkolik bellashuvga taklif qilmoqda.`,
          buttons: [
            {
              label: 'Rad etish',
              cls: 'btn-ghost btn-sm',
              onClick: () => {
                this.wsSend({ type: 'respond_invite', inviteId: msg.inviteId, accept: false });
                this.hideInviteToast();
              },
            },
            {
              label: 'Qabul qilish',
              cls: 'btn-primary btn-sm',
              onClick: () => {
                soundEngine.init();
                this.wsSend({ type: 'respond_invite', inviteId: msg.inviteId, accept: true });
                this.hideInviteToast();
              },
            },
          ],
        });
        break;

      case 'invite_resolved':
        if (this.activeInviteId === msg.inviteId) {
          this.hideInviteToast();
        }
        if (msg.status === 'declined') {
          this.showToast(`${msg.byName || 'Raqib'} taklifni rad etdi.`);
        } else if (msg.status === 'expired') {
          this.showToast('Taklif muddati tugadi.');
        }
        break;

      case 'match_start':
        this.hideInviteToast();
        this.searchingMatch = false;
        this.waitingRoomCode = null;
        this.el.waitingRoomBox.classList.add('hidden');
        this.updateQuickMatchButton();
        this.startOnlineMatch(msg);
        break;

      case 'match_state':
        this.handleOnlineMatchState(msg);
        break;

      case 'rtc':
        this.link.signal(msg);
        break;

      case 'cam':
        this.link.peerMeta(msg, performance.now());
        break;

      case 'resume_failed':
        this.keepToken(false);
        if (this.onlineMatch) { this.onlineMatch = null; this.openLobby(false); this.showToast('O‘yin tugab bo‘lgan ekan.'); }
        this.sendProfileUpdate();
        break;

      case 'opponent_lost':
        this.link.end();
        this.showToast(`Raqib aloqasi uzildi. ${msg.seconds} soniya kutamiz...`);
        break;

      case 'opponent_back':
        this.showToast('Raqib qaytdi, o‘yin davom etadi!');
        if (this.onlineMatch) this.startLink(this.onlineMatch.side);
        break;

      case 'reaction':
        this.showReactionToast(`${msg.fromName}: ${msg.text}`);
        break;

      case 'rematch_requested':
        this.showToast(`${msg.fromName} qayta o'ynashni taklif qilmoqda!`);
        break;

      case 'rematch_started':
        this.el.matchOverModal.classList.add('hidden');
        this.el.btnRematch.disabled = false;
        this.el.btnRematch.textContent = 'Qayta o‘ynash';
        this.lastScoreKey = '';
        this.arena.opp?.stopGesture();
        this.showToast("Yangi partiya boshlandi!");
        break;

      case 'match_ended':
        this.keepToken(false);
        this.link.end();
        this.setVideo(false);
        this.onlineMatch = null;
        this.el.matchOverModal.classList.add('hidden');
        this.openLobby(false);
        if (msg.reason === 'tour_next') { this.social.go('tours'); const t = this.social.tl.find((x) => x.mine && x.state !== 'open'); if (t) this.social.openTour(t.id); break; }
        this.showToast(msg.reason === 'opponent_disconnected' ? 'Raqib aloqani uzdi.' : "Raqib o'yindan chiqdi.");
        break;

      case 'error_toast':
        this.showToast(msg.message);
        break;
    }
  }

  renderOnlinePlayers() {
    const q = this.el.inputPlayerSearch.value.trim().toLowerCase();
    const others = this.lobbyPlayers.filter((p) => p.id !== this.selfId && (!q || p.name.toLowerCase().includes(q) || (p.user || '').includes(q)));
    const text = { idle: 'bo‘sh', searching: 'raqib qidirmoqda', waiting_room: 'xonada kutmoqda', in_match: 'o‘yinda' };
    this.el.onlinePlayersList.replaceChildren(...(others.length ? others.slice(0, 80).map((p) => h('div.p-row', { role: 'listitem' }, setAv(h('span.av'), p, p.status), h('div.t', {}, h('strong', {}, p.name), h('small', {}, `${text[p.status] || ''} · reyting ${p.rating ?? '—'} · ${p.ping} ms · ${p.controlMode === 'camera' ? 'kamera' : 'barmoq'}`)), p.status === 'idle' ? h('button.btn.btn-primary.btn-sm', { onclick: () => { soundEngine.init(); this.wsSend({ type: 'send_invite', toId: p.id, winScore: 11, assistMode: this.prefs.assistMode }); } }, 'Taklif') : null)) : [h('div.empty', {}, q ? 'Bunday o‘yinchi onlayn emas.' : 'Hozir boshqa o‘yinchi yo‘q. Do‘stingizga havola yuboring yoki bot bilan o‘ynang.', h('br'), h('button.btn.btn-secondary', { onclick: () => this.social.share('Stol tennisi o‘ynaymizmi?', location.origin + '/') }, 'Havola yuborish'))]));
  }

  updateQuickMatchButton() {
    this.el.searchBox.classList.toggle('hidden', !this.searchingMatch);
    if (this.searchingMatch) this.social.tick();
  }

  stopSearch() {
    if (this.searchingMatch) this.wsSend({ type: 'cancel_find_match' });
    this.searchingMatch = false;
    this.updateQuickMatchButton();
  }

  // --- Match Lifecycle ---
  startBotMatch(opt = {}) {
    if (!opt.keepSearch) this.stopSearch();
    if (!opt.practice) this.social.practice = null;
    const diff = opt.diff || this.prefs.botDifficulty, winScore = opt.winScore || 11;
    this.botRally = 0;
    document.getElementById('match-over-reward').classList.add('hidden');
    this.el.btnRematch.classList.remove('hidden');
    this.el.btnRematch.disabled = false;
    this.el.btnRematch.textContent = 'Qayta o‘ynash';
    this.afterBot = null;
    if (this.onlineMatch) {
      this.wsSend({ type: 'leave_match' });
      this.onlineMatch = null;
    }
    this.stopOnline();
    this.gameMode = 'bot';
    this.appView = 'playing';
    this.lastPhase = null;
    this.lastScoreKey = '';

    this.enterPlayScreen();
    this.arena.opp?.stopGesture();
    this.arena.setOppColor('#d21f35');
    this.bot = new Bot({ difficulty: diff, mind: loadMind() });
    this.botState = Physics.createMatchState({
      mode: 'bot',
      bot: this.bot,
      botDifficulty: diff,
      assistMode: this.prefs.assistMode,
      winScore,
    });
    Physics.resetBallForServe(this.botState);

    const diffNames = { easy: 'Oson', medium: "O'rta", hard: 'Qiyin' };
    this.el.hudP1Name.textContent = this.prefs.name;
    this.el.hudP2Name.textContent = `Bot (${diffNames[diff] || "O'rta"})`;
    this.el.hudP1Chip.style.background = this.prefs.paddleColor;
    this.el.hudP2Chip.style.background = '#0284c7';
    this.el.hudMatchMeta.textContent = `${winScore} ochko • ${opt.label || 'Bot'}`;
    this.el.hudPingBadge.textContent = 'oflayn AI';

    this.el.lobbyOverlay.classList.add('hidden');
    this.el.matchOverModal.classList.add('hidden');
    this.el.matchFooter.classList.remove('hidden');
    this.el.reactionBar.classList.add('hidden');
    this.updateScoreboardUI(this.botState.score, this.botState.server, 1);
  }

  startOnlineMatch(info) {
    this.enterPlayScreen();
    this.arena.opp?.stopGesture();
    this.arena.setOppColor(info.opponent.paddleColor);
    this.botState = null;
    this.gameMode = 'online';
    this.appView = 'playing';
    this.lastPhase = null;
    this.lastScoreKey = '';

    this.onlineMatch = {
      roomId: info.roomId,
      side: info.side, // 1 or -1
      opponent: info.opponent,
      winScore: info.winScore || 11,
      comfort: info.assistMode !== 'pro',
      snapshot: null,
      interpBall: { x: 0, y: 0.2, z: info.side === 1 ? 1.56 : -1.56, vx: 0, vy: 0, vz: 0, sx: 0, sy: 0, sz: 0 },
      interpOpp: { x: -0.3, y: 0.2, z: -1.5, vx: 0, vz: 0, nx: 0, ny: 0.05, nz: 1, roll: 0, step: 0 },
      myStep: 0,
    };

    this.el.hudP1Name.textContent = this.prefs.name;
    this.el.hudP2Name.textContent = info.opponent.name;
    this.el.hudP1Chip.style.background = this.prefs.paddleColor;
    this.el.hudP2Chip.style.background = info.opponent.paddleColor || '#0284c7';
    this.el.hudMatchMeta.textContent = `${this.onlineMatch.winScore} ochko • Onlayn`;

    this.el.lobbyOverlay.classList.add('hidden');
    this.el.matchOverModal.classList.add('hidden');
    this.el.matchFooter.classList.remove('hidden');
    this.el.reactionBar.classList.remove('hidden');
    this.el.btnRematch.disabled = false;
    this.el.btnRematch.textContent = 'Qayta o‘ynash';
    this.el.btnRematch.classList.toggle('hidden', !!info.tour);
    document.getElementById('match-over-reward').classList.add('hidden');
    document.getElementById('sheet').classList.add('hidden');
    this.arena.updateCamera?.(1, 0, this.arena.ball.position, true);
    if (!info.resumed) this.showPointBanner(`${this.prefs.name} — ${info.opponent.name}`, `Reyting ${info.opponent.rating ?? '—'}${info.fee ? `, tikilgan ${info.fee * 2} tanga` : ''}`);
    this.keepToken(true);
    this.startLink(info.side);
    if (info.resumed) this.showToast('O‘yinga qaytdingiz!');
  }

  startLink(side) {
    this.link.begin(side);
    this.setVideo(false);
    this.el.btnHudVideo.classList.remove('hidden');
    this.askVideo();
  }

  stopOnline() {
    this.keepToken(false);
    this.link.end();
    this.setVideo(false);
    this.el.btnHudVideo.classList.add('hidden');
  }

  handleOnlineMatchState(snap) {
    if (!this.onlineMatch) return;
    const m = this.onlineMatch;
    const s = m.side; // 1 or -1

    // Map canonical server coords to local (+Z) viewer coords
    const mapVec = (v) => ({
      x: v.x * s,
      y: v.y,
      z: v.z * s,
      vx: (v.vx || 0) * s,
      vy: v.vy || 0,
      vz: (v.vz || 0) * s,
      sx: (v.sx || 0) * s,
      sy: v.sy || 0,
      sz: (v.sz || 0) * s,
    });

    const localBall = mapVec(snap.ball);
    const canonicalOpp = s === 1 ? snap.p2 : snap.p1;
    const o = canonicalOpp;
    const localOpp = { x: o.x * s, y: o.y, z: (o.z + (o.step || 0)) * s, vx: o.vx * s, vy: o.vy, vz: o.vz * s, nx: o.nx * s, ny: o.ny, nz: o.nz * s, roll: (o.roll || 0) * s, bh: o.bh };
    m.myStep = ((s === 1 ? snap.p1 : snap.p2).step || 0) * s;

    m.snapshot = snap;
    m.targetBall = localBall;
    m.targetOpp = localOpp;

    // Process server events for crisp audio & ripples
    if (Array.isArray(snap.events)) {
      for (const ev of snap.events) {
        if (this.worldEvent(ev, s)) continue;
        if (ev.type === 'point') {
          const iWon = ev.winner === s;
          this.afterPoint(iWon, snap.rallyCount);
          this.showPointBanner(iWon ? '+1 Ochko Sizga!' : 'Raqib ochko oldi', snap.pointReason);
        } else if (ev.type === 'match_over') {
          const iWon = ev.winner === s;
          this.finishScene(iWon);
          this.showMatchOver(iWon, s === 1 ? snap.score[0] : snap.score[1], s === 1 ? snap.score[1] : snap.score[0], m.opponent.name);
        }
      }
    }

    const myScore = s === 1 ? snap.score[0] : snap.score[1];
    const oppScore = s === 1 ? snap.score[1] : snap.score[0];
    this.updateScoreboardUI([myScore, oppScore], snap.server, s);

    const myTurnServe = snap.phase === 'serve_ready' && snap.server === s;
    this.el.servePrompt.classList.toggle('hidden', !myTurnServe);
  }

  /** To'p bilan bog'liq hodisa: ovoz, to'r tebranishi, silkinish. Koordinatalar o'z tomonimizga aylantiriladi */
  worldEvent(ev, s) {
    const p = [(ev.x || 0) * s, ev.y || 0, (ev.z || 0) * s];
    if (ev.type === 'hit') {
      const mine = ev.side === s;
      soundEngine.paddle(p, ev.speed, ev.smash);
      this.arena.triggerHitEffect(mine, ev.smash);
      if (mine && this.prefs.vibro !== false && navigator.vibrate) { try { navigator.vibrate(ev.smash ? 22 : 9); } catch {} }
    } else if (ev.type === 'bounce') soundEngine.table(p, ev.speed);
    else if (ev.type === 'floor') soundEngine.floor(p, ev.speed);
    else if (ev.type === 'net') { soundEngine.net(p, ev.speed); this.arena.netHit(p[0], ev.speed, ev.clipped ? 0.5 : 1); }
    else if (ev.type === 'let') this.showPointBanner('Qayta podacha', "To'p to'rga tegib o'tdi");
    else if (ev.type !== 'toss') return false;
    return true;
  }

  afterPoint(won, rally) {
    soundEngine.point(won);
    if (rally >= 7) soundEngine.applause(1.8, 56);
  }

  finishScene(iWon) {
    soundEngine.applause(4.5, 63);
    this.arena.opp?.gesture(iWon ? 'm_gestic_shrug_01' : 'm_cheer_01');
    try { this.wake?.release(); } catch {}
  }

  /** APK fonga o'tdi yoki qaytdi: fonda kamera va ovoz o'chadi */
  async setActive(on) {
    const ctx = soundEngine.O?.ctx;
    if (!on) { this.camWas = this.tracker.cameraReady; if (this.camWas) this.tracker.stopCamera(); ctx?.suspend?.().catch(() => {}); return; }
    ctx?.resume?.().catch(() => {});
    if (this.camWas) { this.camWas = false; await this.tracker.startCamera(); }
  }

  /** Telefonning "orqaga" tugmasi (APK). false: ilova yig'iladi */
  goBack() {
    const E = this.el, open = (e) => e && !e.classList.contains('hidden');
    if (open(document.getElementById('sheet'))) { this.social.close(); return true; }
    if (open(E.settingsModal)) { E.settingsModal.classList.add('hidden'); return true; }
    if (open(document.getElementById('search-box'))) { document.getElementById('btn-search-stop').click(); return true; }
    if (open(E.waitingRoomBox)) { E.btnCancelRoom.click(); return true; }
    if (open(E.matchOverModal)) { E.btnBackLobby.click(); return true; }
    if (!open(E.lobbyOverlay)) { E.btnHudLobby.click(); return true; }
    return this.social.back();
  }

  /** Taklif havolasi ilova ichida ochildi: ?room= ?dost= ?turnir= */
  openLink(q) {
    if (q.get('room')) { const code = q.get('room').trim().toUpperCase(); if (this.wsConnected) this.wsSend({ type: 'join_room', code }); else this.pendingRoomFromUrl = code; }
    this.social.wantFriend = q.get('dost') || this.social.wantFriend; this.social.wantTour = q.get('turnir') || this.social.wantTour;
    if (this.wsConnected && this.social.me) this.social.wants();
  }

  openLobby(canResume) {
    this.appView = 'lobby';
    this.el.btnResumeGame.classList.toggle('hidden', !canResume || (!this.botState && !this.onlineMatch));
    this.el.lobbyOverlay.classList.remove('hidden');
  }

  requestServe() {
    if (this.appView !== 'playing') return;
    if (this.gameMode === 'bot' && this.botState) {
      Physics.triggerQuickServe(this.botState, 1);
    } else if (this.gameMode === 'online' && this.onlineMatch) {
      this.wsSend({ type: 'serve' });
    }
  }

  updateScoreboardUI(localScores, canonicalServer, localSide) {
    const key = `${localScores[0]}:${localScores[1]}:${canonicalServer}`;
    if (key === this.lastScoreKey) return;
    this.lastScoreKey = key;

    this.arena.setBoard(this.prefs.name, this.el.hudP2Name.textContent, localScores[0], localScores[1]);
    this.el.hudP1Score.textContent = String(localScores[0]);
    this.el.hudP2Score.textContent = String(localScores[1]);
    this.el.serveDotP1.classList.toggle('active', canonicalServer === localSide);
    this.el.serveDotP2.classList.toggle('active', canonicalServer !== localSide);
  }

  showPointBanner(title, sub) {
    this.el.pointBannerTitle.textContent = title;
    this.el.pointBannerSub.textContent = sub || '';
    this.el.pointBanner.classList.remove('hidden');
    clearTimeout(this.bannerTimer);
    this.bannerTimer = setTimeout(() => {
      this.el.pointBanner.classList.add('hidden');
    }, 1250);
  }

  showMatchOver(iWon, myScore, oppScore, oppName) {
    this.el.matchOverBadge.textContent = this.gameMode === 'online' ? "Onlayn bellashuv yakuni" : "Bot bilan o'yin yakuni";
    this.el.matchOverTitle.textContent = iWon ? "Tabriklaymiz! Siz g'olib bo'ldingiz!" : "Bu safar raqib g'alaba qozondi";
    this.el.finalP1Name.textContent = this.prefs.name;
    this.el.finalP2Name.textContent = oppName;
    this.el.finalP1Score.textContent = String(myScore);
    this.el.finalP2Score.textContent = String(oppScore);
    this.el.matchOverNote.textContent = iWon ? "Ajoyib o'yin! Qayta bellashib natijani mustahkamlang." : "Markazni moslab, yana bir bor urinib ko'ring.";
    this.el.matchOverModal.classList.remove('hidden');
  }

  showInviteToast({ title, desc, buttons }) {
    this.el.inviteToastTitle.textContent = title;
    this.el.inviteToastDesc.textContent = desc;
    this.el.inviteToastActions.innerHTML = '';
    for (const b of buttons) {
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.className = `btn ${b.cls}`;
      btn.textContent = b.label;
      btn.addEventListener('click', b.onClick);
      this.el.inviteToastActions.appendChild(btn);
    }
    this.el.inviteToast.classList.remove('hidden');
  }

  hideInviteToast() {
    this.activeInviteId = null;
    this.el.inviteToast.classList.add('hidden');
  }

  showReactionToast(text) {
    this.el.reactionToast.textContent = text;
    this.el.reactionToast.classList.remove('hidden');
    clearTimeout(this.reactionTimer);
    this.reactionTimer = setTimeout(() => {
      this.el.reactionToast.classList.add('hidden');
    }, 2200);
  }

  showToast(text) {
    this.el.globalToast.textContent = text;
    this.el.globalToast.classList.remove('hidden');
    clearTimeout(this.toastTimer);
    this.toastTimer = setTimeout(() => {
      this.el.globalToast.classList.add('hidden');
    }, 3200);
  }

  /** O'z qo'limiz: kuzatuv natijasi + qulay rejimdagi yordam. Hisob ham aynan shu joyda bo'ladi */
  drawMe(pose, ball, step, assist, holding, dt) {
    const p = { x: pose.x, y: pose.y, z: pose.z + step, nx: pose.nx, ny: pose.ny, nz: pose.nz, roll: pose.roll, bh: pose.bh };
    const a = Physics.assistOffset(ball, p, 1, assist);
    p.x += a.x; p.y += a.y;
    this.arena.updatePlayerHand(p, { holding, ball }, dt);
    this.whoosh({ ...p, vx: pose.vx, vy: pose.vy, vz: pose.vz }, 1);
  }

  whoosh(p, who) {
    const v = Math.hypot(p.vx || 0, p.vy || 0, p.vz || 0), k = who === 1 ? 'w1' : 'w2', now = performance.now();
    if (v > 4.2 && now - (this[k] || 0) > 380) { this[k] = now; soundEngine.whoosh([p.x, p.y, p.z], v); }
  }

  // --- Main 60-120fps Loop ---
  frameLoop(nowMs) {
    const dt = Math.min(0.05, Math.max(0.001, (nowMs - this.lastFrameMs) / 1000));
    this.lastFrameMs = nowMs;

    // 1. Update hand tracking (camera + One-Euro filter or mouse fallback)
    this.govern(nowMs - (this.prevMs || nowMs), nowMs);
    this.prevMs = nowMs;
    const pose = this.tracker.update(nowMs);
    this.link.tick(nowMs, this.tracker.cameraReady);
    const comfort = this.prefs.assistMode === 'comfort';

    // Update PiP diagnostics when camera active
    if (this.tracker.cameraReady) {
      this.el.pipFpsLabel.textContent = `Kuzatuv: ${this.tracker.trackingFps || 30} FPS`;
      if (pose.handDetected) {
        this.el.pipHandLabel.textContent = `${pose.detectedSide} qo'l topildi`;
        this.el.pipStatusDot.className = 'status-dot online';
      } else {
        this.el.pipHandLabel.textContent = "Qo'lingizni ko'rsating";
        this.el.pipStatusDot.className = 'status-dot warn';
      }
    }

    // 2. Active simulation
    if (this.appView === 'playing') {
      if (this.gameMode === 'bot' && this.botState) {
        const canonical = Physics.localToCanonicalPaddle(pose, 1);
        Physics.applyPaddleInput(this.botState, 1, canonical, dt);
        Physics.stepPhysics(this.botState, dt);

        // Process Bot match events
        for (const ev of this.botState.events) {
          if (ev.type === 'bounce' && ev.side === -1 && this.botState.lastHitter === 1) this.bot.bounced(ev.x);
          if (this.worldEvent(ev, 1)) continue;
          if (ev.type === 'point') {
            saveMind(this.bot.mind);
            this.botRally = Math.max(this.botRally, this.botState.rallyCount);
            const won = ev.winner === 1;
            this.afterPoint(won, this.botState.rallyCount);
            this.showPointBanner(won ? '+1 Ochko Sizga!' : 'Bot ochko oldi', this.botState.pointReason);
          } else if (ev.type === 'match_over') {
            const won = ev.winner === 1;
            this.finishScene(won);
            this.showMatchOver(won, this.botState.score[0], this.botState.score[1], this.el.hudP2Name.textContent);
            this.afterBot = this.social.botDone(won, this.botRally);
            if (this.afterBot) { this.el.matchOverTitle.textContent = this.afterBot.title; this.el.btnRematch.textContent = this.afterBot.btn; }
          }
        }

        const st = this.botState, ball = st.ball, live = st.phase === 'rally' || st.phase === 'serve_flight', p2 = st.paddles.p2;
        this.arena.updateBall(ball, dt);
        this.drawMe(pose, ball, st.paddles.p1.step || 0, comfort && st.phase === 'rally' && st.lastHitter === -1, st.phase === 'serve_ready' && st.server === 1, dt);
        this.arena.updateOpponentHand(p2, { bodyX: p2.bodyX, bodyZ: p2.bodyZ, holding: st.server === -1 && (st.phase === 'serve_ready' || st.phase === 'serve_toss'), crouch: live || st.phase === 'serve_ready' ? 1 : 0.25, mood: this.bot.mood }, dt);
        this.whoosh(p2, -1);
        this.updateScoreboardUI(this.botState.score, this.botState.server, 1);
        this.el.servePrompt.classList.toggle('hidden', this.botState.phase !== 'serve_ready' || this.botState.server !== 1);
      } else if (this.gameMode === 'online' && this.onlineMatch) {
        // Stream local paddle to server at ~60Hz
        if (nowMs - this.lastSentPaddleAt >= 15) {
          this.lastSentPaddleAt = nowMs;
          this.wsSend({
            type: 'paddle',
            x: Math.round(pose.x * 1000) / 1000,
            y: Math.round(pose.y * 1000) / 1000,
            z: Math.round(pose.z * 1000) / 1000,
            vx: Math.round(pose.vx * 100) / 100,
            vy: Math.round(pose.vy * 100) / 100,
            vz: Math.round(pose.vz * 100) / 100,
            nx: Math.round(pose.nx * 1000) / 1000,
            ny: Math.round(pose.ny * 1000) / 1000,
            nz: Math.round(pose.nz * 1000) / 1000,
            roll: Math.round(pose.roll * 100) / 100,
            pitch: Math.round(pose.pitch * 100) / 100,
            yaw: Math.round(pose.yaw * 100) / 100,
            bh: pose.bh === null ? undefined : pose.bh,
          });
        }

        // Smoothly interpolate opponent hand & ball between 60Hz snapshots
        const m = this.onlineMatch;
        if (m.targetBall) {
          const b = m.interpBall;
          const tb = m.targetBall;
          tb.x += tb.vx * dt; tb.y += tb.vy * dt; tb.z += tb.vz * dt; // paketlar orasida to'p o'z yo'lida uchadi
          const jump = Math.hypot(tb.x - b.x, tb.y - b.y, tb.z - b.z) > 0.45;
          if (jump) {
            Object.assign(b, tb);
          } else {
            const blend = Math.min(1, dt * 32);
            b.x += (tb.x - b.x) * blend;
            b.y += (tb.y - b.y) * blend;
            b.z += (tb.z - b.z) * blend;
            b.vx = tb.vx;
            b.vy = tb.vy;
            b.vz = tb.vz;
            b.sx = tb.sx;
            b.sy = tb.sy;
            b.sz = tb.sz;
          }
          this.arena.updateBall(b, dt);
        }
        if (m.targetOpp) {
          const o = m.interpOpp;
          const to = m.targetOpp;
          const blend = Math.min(1, dt * 24);
          for (const k of ['x', 'y', 'z', 'vx', 'vy', 'vz', 'nx', 'ny', 'nz', 'roll']) o[k] += ((to[k] || 0) - (o[k] || 0)) * blend;
          o.bh = to.bh;
          const sn = m.snapshot, live = sn.phase === 'rally' || sn.phase === 'serve_flight' || sn.phase === 'serve_ready';
          this.arena.updateOpponentHand(o, { holding: sn.server !== m.side && (sn.phase === 'serve_ready' || sn.phase === 'serve_toss'), crouch: live ? 1 : 0.3, cam: this.link.meta, video: this.el.chkHideOpp.checked ? null : this.link.source() }, dt);
          this.whoosh(o, -1);
        }
        const sn = m.snapshot;
        this.drawMe(pose, m.interpBall, m.myStep || 0, !!sn && sn.phase === 'rally' && m.interpBall.vz > 0.3 && m.comfort, !!sn && sn.phase === 'serve_ready' && sn.server === m.side, dt);
      }
    } else {
      // Idle showcase in lobby background
      const w = Math.sin(nowMs * 0.0011) * 0.2;
      this.arena.updateBall({ x: 0.1, y: 0.02, z: 0.5, vx: 0, vy: 0, vz: 0 }, dt);
      this.drawMe(pose, this.arena.ball.position, 0, false, false, dt);
      this.arena.updateOpponentHand({ x: -0.3 + w, y: 0.2 + 0.03 * Math.sin(nowMs * 0.002), z: -1.55, nx: 0, ny: 0.05, nz: 1, roll: 0 }, { crouch: 0.6 }, dt);
    }

    this.arena.updateCamera(dt, this.arena.me ? this.arena.me.body.x : pose.x, this.arena.ball.position, this.appView === 'playing');
    const c = this.arena.camera;
    if (c) { const f = c.getWorldDirection(this._dir || (this._dir = new THREE.Vector3())); soundEngine.listen([c.position.x, c.position.y, c.position.z], [f.x, f.y, f.z]); }
    if (!this.social.covers) this.arena.render(dt);
    requestAnimationFrame((t) => this.frameLoop(t));
  }
}

window.addEventListener('DOMContentLoaded', () => {
  window.__pingPongApp = new TableTennisApp();
});
