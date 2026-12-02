"use client";

import { ACCESS } from "@/lib/access";
import { AccessGuard } from "@/components/layout/AccessGuard";
import { TemplatesPage } from "@/features/shifts/TemplatesPage";

export default function ShiftTemplatesRoute() {
  return (
    <AccessGuard rule={ACCESS.shifts}>
      <TemplatesPage />
    </AccessGuard>
  );
}
