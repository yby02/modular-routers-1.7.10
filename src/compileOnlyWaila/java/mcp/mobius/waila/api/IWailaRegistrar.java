package mcp.mobius.waila.api;

/** Compile-time ABI subset of Waila 1.7.10. Runtime implementations come from the installed Waila jar. */
public interface IWailaRegistrar {
    void registerBodyProvider(IWailaDataProvider provider, Class type);
    void registerNBTProvider(IWailaDataProvider provider, Class type);
}
