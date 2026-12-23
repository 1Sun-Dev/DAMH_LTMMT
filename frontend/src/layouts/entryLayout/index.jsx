import Bubble from '~/components/common/bubble';
import Logo from '~/components/common/logo';
import { cn } from '~/utils/cn';

/** Màn vào cửa (khách và nhân viên đăng nhập): trái là lời dẫn, phải là form trên thẻ trắng, nền cùng kiểu với landing. plain: không có form thì bỏ thẻ. */
export default function EntryLayout({ title, description, plain, children }) {
  return (
    <div className="relative flex min-h-dvh flex-col bg-primary-mist">
      {/* Nền đứng yên để người dùng tập trung gõ */}
      <div aria-hidden="true" className="pointer-events-none absolute inset-0 overflow-hidden">
        <Bubble className="absolute -top-24 right-0 rotate-6 rounded-br-none opacity-20" />
        <Bubble dots className="absolute -bottom-72 -left-32 -rotate-12 rounded-bl-none opacity-25" />
      </div>
      <header className="relative mx-auto flex h-header w-full max-w-content items-center px-5 md:px-8"><Logo /></header>
      <main className="relative mx-auto grid w-full max-w-content flex-1 content-start gap-8 px-5 py-8 md:grid-cols-2 md:content-center md:gap-16 md:px-8">
        <div className="md:self-center">
          <h1 className="text-page-title">{title}</h1>
          <p className="mt-3 max-w-prose text-fg-muted">{description}</p>
        </div>
        <div className={cn('w-full max-w-entry md:justify-self-end', !plain && 'rounded-panel bg-surface p-6 shadow-menu md:p-8')}>{children}</div>
      </main>
    </div>
  );
}
