package com.xiaofiovo.lspguard.container.container;

import java.lang.reflect.Method;

/**
 * One method-level interception inside a Binder proxy. Matches by method name, like
 * VirtualApp/BlackBox MethodInvocationStub.
 */
public interface MethodProxy {

    String name();

    Object call(Object who, Method method, Object[] args) throws Throwable;
}
