package com.xiaofiovo.lspguard.container.container;

import android.util.Log;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

/**
 * Generic dynamic-proxy dispatcher for a system service interface. Subclasses register
 * MethodProxy instances by method name; unmatched calls go to the original service object.
 */
public abstract class MethodInvocationStub<T> implements InvocationHandler {

    private static final String TAG = "LspContainer";

    protected final T mBase;
    private final Map<String, MethodProxy> mProxies = new HashMap<String, MethodProxy>();

    protected MethodInvocationStub(T base) {
        mBase = base;
        onBindMethods();
    }

    protected abstract void onBindMethods();

    protected final void addMethodProxy(MethodProxy proxy) {
        mProxies.put(proxy.name(), proxy);
    }

    @SuppressWarnings("unchecked")
    public T proxy(Class<T> iface) {
        return (T) Proxy.newProxyInstance(iface.getClassLoader(),
            new Class<?>[]{iface}, this);
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
        if (method.getDeclaringClass() == Object.class) {
            if ("toString".equals(method.getName())) {
                return "LspContainerProxy(" + mBase + ")";
            }
            if ("hashCode".equals(method.getName())) {
                return System.identityHashCode(proxy);
            }
            if ("equals".equals(method.getName())) {
                return proxy == args[0];
            }
        }
        MethodProxy methodProxy = mProxies.get(method.getName());
        if (methodProxy != null) {
            try {
                return methodProxy.call(mBase, method, args);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            } catch (Throwable t) {
                Log.w(TAG, "proxy " + method.getName() + " failed", t);
                throw t;
            }
        }
        try {
            return method.invoke(mBase, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    protected static Object invokeOriginal(Object who, Method method, Object[] args)
        throws Throwable {
        try {
            return method.invoke(who, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }
}
