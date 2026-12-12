
package org.example.lyric.core;

import org.example.lyric.processor.LanguageProcessor;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 语言处理器注册中心。
 */
@Component
public class ProcessorRegistry {

    private final Map<String, LanguageProcessor> processors = new HashMap<>();

    public ProcessorRegistry(List<LanguageProcessor> processorList) {
        for (LanguageProcessor processor : processorList) {
            register(processor);
        }
    }

    // 注册语言处理器
    public void register(LanguageProcessor processor) {
        processors.put(
                processor.getLanguageCode().toLowerCase(),
                processor
        );
    }

    // 根据语种代码获取处理器
    public LanguageProcessor getProcessor(String languageCode) {
        LanguageProcessor processor =
                processors.get(languageCode.toLowerCase());

        if (processor == null) {
            throw new IllegalArgumentException(
                    "暂不支持该语种：" + languageCode
            );
        }

        return processor;
    }

    // 判断是否已注册该语种
    public boolean contains(String languageCode) {
        return processors.containsKey(languageCode.toLowerCase());
    }
}
