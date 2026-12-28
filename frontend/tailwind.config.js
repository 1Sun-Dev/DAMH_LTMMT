// Pha một màu gốc: pct% màu gốc + phần còn lại là trắng; dark > 0 thì pha thêm đen.
const tone = (name, pct = 100, dark = 0) => {
  let color = `rgb(var(--c-${name}))`;
  if (dark) color = `color-mix(in srgb, ${color} ${100 - dark}%, black)`;
  if (pct < 100) color = `color-mix(in srgb, ${color} ${pct}%, white)`;
  return ({ opacityValue }) =>
    opacityValue === undefined || opacityValue === '1'
      ? color
      : `color-mix(in srgb, ${color} calc(${opacityValue} * 100%), transparent)`;
};

/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,jsx}'],
  theme: {
    extend: {
      // Mọi màu sinh ra từ 5 màu gốc trong src/index.css. Đổi màu chủ đạo thì sửa --c-primary ở đó.
      colors: {
        // ngọc: DEFAULT chỉ làm NỀN (chữ mực đè lên); chữ và viền focus dùng bản đậm "deep"
        primary: { DEFAULT: tone('primary'), hover: tone('primary', 100, 10), mist: tone('primary', 9), soft: tone('primary', 14), line: tone('primary', 45), deep: tone('primary', 100, 45) },
        heading: tone('neutral'),
        fg: { DEFAULT: tone('neutral'), muted: tone('neutral', 72) },
        canvas: { DEFAULT: tone('neutral', 4), dark: tone('neutral') },
        surface: tone('neutral', 0),
        hover: tone('neutral', 5),
        track: tone('neutral', 10),
        line: { DEFAULT: tone('neutral', 12), strong: tone('neutral', 22) },
        success: tone('success'),
        warning: { DEFAULT: tone('warning'), soft: tone('warning', 10) },
        danger: { DEFAULT: tone('danger'), hover: tone('danger', 100, 15) },
      },
      fontFamily: { sans: ['"Be Vietnam Pro"', 'system-ui', 'sans-serif'] },
      fontSize: {
        'landing-hero': ['52px', { lineHeight: '58px', letterSpacing: '-0.03em', fontWeight: '800' }],
        'landing-screen': ['44px', { lineHeight: '52px', letterSpacing: '-0.03em', fontWeight: '800' }],
        ticket: ['96px', { lineHeight: '120px', fontWeight: '800' }],
        'page-title': ['32px', { lineHeight: '40px', letterSpacing: '-0.025em', fontWeight: '800' }],
        'card-title': ['17px', { lineHeight: '24px', fontWeight: '700' }],
        ui: ['14px', { lineHeight: '20px' }],
        label: ['13px', { lineHeight: '18px' }],
        tiny: ['12px', { lineHeight: '16px' }],
      },
      spacing: { header: '64px', control: '44px', rail: '64px', column: '320px', door: '240px', knob: '8px', ticket: '136px', story: '200px', shape: '64vmin' },
      maxWidth: { content: '1120px', entry: '440px', bubble: 'min(80%, 60ch)', menu: '280px' },
      minHeight: { stage: '540px' },
      maxHeight: { composer: '140px', demo: '480px', menu: '60vh', media: '320px', dialog: '90vh' },
      borderRadius: { pill: '9999px', input: '12px', tile: '20px', panel: '24px', bubble: '16px', shape: '26%' },
      boxShadow: { menu: '0 8px 24px rgb(var(--c-neutral) / 0.14)' },
    },
  },
};
