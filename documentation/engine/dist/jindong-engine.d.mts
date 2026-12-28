type Nullable<T> = T | null | undefined
declare function KtSingleton<T>(): T & (abstract new() => any);
export declare class Pulse {
    constructor(start: number, duration: number, intensity: number, at: number);
    get start(): number;
    get duration(): number;
    get intensity(): number;
    get at(): number;
}
export declare namespace Pulse {
    /** @deprecated $metadata$ is used for internal purposes, please don't use it in your code, because it can be removed at any moment */
    namespace $metadata$ {
        const constructor: abstract new () => Pulse;
    }
}
export declare class Compiled {
    constructor(pulses: Array<Pulse>, android: Array<Pulse>, problem: Nullable<Problem>);
    get pulses(): Array<Pulse>;
    get android(): Array<Pulse>;
    get problem(): Nullable<Problem>;
}
export declare namespace Compiled {
    /** @deprecated $metadata$ is used for internal purposes, please don't use it in your code, because it can be removed at any moment */
    namespace $metadata$ {
        const constructor: abstract new () => Compiled;
    }
}
export declare class Problem {
    constructor(kind: string, at: number, detail: string);
    get kind(): string;
    get at(): number;
    get detail(): string;
}
export declare namespace Problem {
    /** @deprecated $metadata$ is used for internal purposes, please don't use it in your code, because it can be removed at any moment */
    namespace $metadata$ {
        const constructor: abstract new () => Problem;
    }
}
export declare function compile(source: string): Compiled;