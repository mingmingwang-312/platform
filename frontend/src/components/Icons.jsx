const base = (props) => ({
  width: 22, height: 22, viewBox: '0 0 24 24', fill: 'none', stroke: 'currentColor',
  strokeWidth: 2, strokeLinecap: 'round', strokeLinejoin: 'round', 'aria-hidden': true, ...props,
})

export const MenuIcon = (p) => <svg {...base(p)}><path d="M4 6h16M4 12h16M4 18h16" /></svg>
export const BellIcon = (p) => <svg {...base(p)}><path d="M6 16v-5a6 6 0 0 1 12 0v5l2 2H4zM10 20a2 2 0 0 0 4 0" /></svg>
export const MailIcon = (p) => <svg {...base(p)}><path d="M4 6h16v12H4zM4 7l8 6 8-6" /></svg>
export const PlusIcon = (p) => <svg {...base({ strokeWidth: 2.4, ...p })}><path d="M12 5v14M5 12h14" /></svg>
export const CloseIcon = (p) => <svg {...base(p)}><path d="M6 6l12 12M18 6L6 18" /></svg>
export const BackIcon = (p) => <svg {...base(p)}><path d="M15 5l-7 7 7 7" /></svg>
export const ChevronIcon = ({ dir = 'right', ...p }) => (
  <svg {...base(p)}><path d={dir === 'left' ? 'M15 5l-7 7 7 7' : dir === 'down' ? 'M5 9l7 7 7-7' : 'M9 5l7 7-7 7'} /></svg>
)
export const UserIcon = (p) => <svg {...base(p)}><circle cx="12" cy="8" r="3.8" /><path d="M4.5 20.5c.9-4 3.8-6 7.5-6s6.6 2 7.5 6" /></svg>
export const UsersIcon = (p) => (
  <svg {...base(p)}><circle cx="9" cy="8" r="3.5" /><path d="M2.5 20c.8-3.5 3.4-5.5 6.5-5.5s5.7 2 6.5 5.5M16 4.5a3.5 3.5 0 0 1 0 7M18 14.8c1.9.7 3.1 2.5 3.5 5.2" /></svg>
)
export const MoreIcon = (p) => (
  <svg {...base({ fill: 'currentColor', stroke: 'none', ...p })}><circle cx="12" cy="5" r="1.8" /><circle cx="12" cy="12" r="1.8" /><circle cx="12" cy="19" r="1.8" /></svg>
)
export const MegaphoneIcon = (p) => <svg {...base(p)}><path d="M3 10v4h4l6 4V6L7 10H3zM17 9a4 4 0 0 1 0 6" /></svg>
export const HeartIcon = ({ filled, ...p }) => (
  <svg {...base({ fill: filled ? 'currentColor' : 'none', ...p })}><path d="M12 20s-7.5-4.6-7.5-10A4.3 4.3 0 0 1 12 7.4 4.3 4.3 0 0 1 19.5 10c0 5.4-7.5 10-7.5 10z" /></svg>
)
export const CommentIcon = (p) => <svg {...base(p)}><path d="M4 5h16v11H9l-5 4z" /></svg>
export const PhotoIcon = (p) => <svg {...base(p)}><rect x="3" y="5" width="18" height="14" rx="2" /><circle cx="9" cy="10" r="1.8" /><path d="M21 16l-5-5-8 8" /></svg>
export const PinIcon = (p) => <svg {...base(p)}><path d="M12 21s-6.5-5.6-6.5-11a6.5 6.5 0 0 1 13 0c0 5.4-6.5 11-6.5 11z" /><circle cx="12" cy="10" r="2.3" /></svg>
export const CalendarIcon = (p) => <svg {...base(p)}><rect x="4" y="5" width="16" height="15" rx="2" /><path d="M4 10h16M9 3v4M15 3v4" /></svg>
export const LinkIcon = (p) => <svg {...base(p)}><path d="M10 14a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1 1M14 10a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1-1" /></svg>
export const CheckIcon = (p) => <svg {...base({ strokeWidth: 2.6, ...p })}><path d="M5 12.5l4.5 4.5L19 7.5" /></svg>
export const PollIcon = (p) => <svg {...base(p)}><path d="M5 20V10M12 20V4M19 20v-7" /></svg>
export const SettingsIcon = (p) => (
  <svg {...base(p)}><circle cx="12" cy="12" r="3" /><path d="M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z" /></svg>
)
export const LeaveIcon = (p) => <svg {...base(p)}><path d="M15 4h3a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-3M10 17l-5-5 5-5M5 12h11" /></svg>
export const TrashIcon = (p) => <svg {...base(p)}><path d="M4 7h16M10 11v6M14 11v6M6 7l1 13h10l1-13M9 7V4h6v3" /></svg>
export const CopyIcon = (p) => <svg {...base(p)}><rect x="8" y="8" width="12" height="12" rx="2" /><path d="M16 8V5a1 1 0 0 0-1-1H5a1 1 0 0 0-1 1v10a1 1 0 0 0 1 1h3" /></svg>
export const HomeIcon = (p) => <svg {...base(p)}><path d="M4 11l8-6.5 8 6.5V20h-5.5v-5.5h-5V20H4z" /></svg>
export const PencilIcon = (p) => <svg {...base(p)}><path d="M5 19l1-4L15.5 5.5a2.1 2.1 0 0 1 3 3L9 18zM13.5 7.5l3 3" /></svg>
