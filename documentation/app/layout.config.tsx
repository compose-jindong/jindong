import type { BaseLayoutProps } from "fumadocs-ui/layouts/shared";
import Image from "next/image";
import logo from "@/app/assets/icon.svg";

export const baseOptions: BaseLayoutProps = {
  nav: {
    title: (
      <>
        <Image
          src={logo}
          alt=""
          width={28}
          height={28}
          className="rounded-md"
        />
        <span className="site-name-small">Jindong</span>
      </>
    ),
  },
};
