// Generates every TV icon/banner from icons/icon-512.png.
// Run from the repo root:  node tv/make-icons.js   (needs `npm i sharp` once)
const sharp = require('sharp');
const fs = require('fs');
const path = require('path');

const ROOT = path.join(__dirname, '..');
const SRC = path.join(ROOT, 'icons', 'icon-512.png');
const RES = path.join(__dirname, 'android', 'app', 'src', 'main', 'res');
const BG = '#161616';

const out = (p) => { fs.mkdirSync(path.dirname(p), { recursive: true }); return p; };
const icon = (size, file) => sharp(SRC).resize(size, size).png().toFile(out(file));

// The Drop glyph (arrow out of tray), white, drawn on a 512 grid
const glyph = (stroke = 'white') => `
  <g fill="none" stroke="${stroke}" stroke-width="40" stroke-linecap="round" stroke-linejoin="round">
    <path d="M256 70 V318"/>
    <path d="M150 168 L256 62 L362 168"/>
    <path d="M66 320 V398 Q66 446 114 446 H398 Q446 446 446 398 V320"/>
  </g>`;

async function banner(w, h, file) {
  // Android TV home-screen banner: logo + name, on Drop's dark background
  const g = h * 0.5;                     // glyph box size
  const fs = h * 0.3;                    // wordmark font size
  const gap = h * 0.08;
  const tw = fs * 2.3;                   // approx. width of "Drop" in bold sans
  const x0 = (w - (g * 0.76 + gap + tw)) / 2 - g * 0.12;  // glyph ink spans ~12%..88% of its box
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="${w}" height="${h}" viewBox="0 0 ${w} ${h}">
    <rect width="100%" height="100%" fill="${BG}"/>
    <g transform="translate(${x0}, ${(h - g) / 2}) scale(${g / 512})">${glyph()}</g>
    <text x="${x0 + g * 0.88 + gap}" y="${h / 2 + fs * 0.36}"
      font-family="Helvetica Neue, Helvetica, Arial, sans-serif" font-weight="700"
      font-size="${fs}" letter-spacing="-1" fill="white">Drop</text>
  </svg>`;
  await sharp(Buffer.from(svg)).png().toFile(out(file));
}

async function splashScreen(w, h, file) {
  const g = h * 0.22;
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="${w}" height="${h}">
    <rect width="100%" height="100%" fill="${BG}"/>
    <g transform="translate(${(w - g) / 2}, ${(h - g) / 2}) scale(${g / 512})">${glyph()}</g>
  </svg>`;
  await sharp(Buffer.from(svg)).png().toFile(out(file));
}

(async () => {
  // Android launcher icons
  const dens = { mdpi: 48, hdpi: 72, xhdpi: 96, xxhdpi: 144, xxxhdpi: 192 };
  for (const [d, s] of Object.entries(dens)) {
    await icon(s, path.join(RES, `mipmap-${d}`, 'ic_launcher.png'));
  }
  // Android TV banner (320x180 @ xhdpi, per Google's TV guidelines)
  await banner(320, 180, path.join(RES, 'drawable-xhdpi', 'banner.png'));
  await banner(640, 360, path.join(RES, 'drawable-xxxhdpi', 'banner.png'));
  // Launch-screen logo (pixel size, not density scaled)
  await icon(220, path.join(RES, 'drawable-nodpi', 'splash_logo.png'));

  // Samsung Tizen
  await icon(512, path.join(__dirname, 'tizen', 'icon.png'));

  // LG webOS
  await icon(80, path.join(__dirname, 'webos', 'icon.png'));
  await icon(130, path.join(__dirname, 'webos', 'largeIcon.png'));
  await splashScreen(1920, 1080, path.join(__dirname, 'webos', 'splash.png'));

  console.log('TV icons generated.');
})().catch((e) => { console.error(e); process.exit(1); });
