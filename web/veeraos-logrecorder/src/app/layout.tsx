import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "VeeraOS Log Recorder",
  description: "Live diagnostic, OTA, add-on, and feedback log dashboard for VeeraOS (Android 18 Beta 2 PC)",
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en">
      <body>{children}</body>
    </html>
  );
}
