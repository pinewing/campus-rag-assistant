package com.school.rag.doc;

import com.school.rag.model.Doc;
import com.school.rag.repository.DocRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 启动时导入系统预置的原创课程资料（classpath:sample-materials/*.txt）。
 * 预置资料直接置为 approved，可被问答检索召回；导入按文件名幂等，重复启动不会重复入库。
 */
@Component
public class SampleDataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SampleDataInitializer.class);

    private final DocService docService;
    private final DocRepository docRepository;

    public SampleDataInitializer(DocService docService, DocRepository docRepository) {
        this.docService = docService;
        this.docRepository = docRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        Set<String> existingFileNames = docRepository.findAll().stream()
                .map(Doc::getFileName)
                .collect(Collectors.toSet());

        Resource[] resources;
        try {
            PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
            Resource[] txt = resolver.getResources("classpath*:sample-materials/*.txt");
            Resource[] md = resolver.getResources("classpath*:sample-materials/*.md");
            resources = new Resource[txt.length + md.length];
            System.arraycopy(txt, 0, resources, 0, txt.length);
            System.arraycopy(md, 0, resources, txt.length, md.length);
        } catch (Exception e) {
            log.warn("扫描预置课程资料失败：{}", e.getMessage());
            return;
        }

        int imported = 0;
        for (Resource res : resources) {
            String fileName = res.getFilename();
            if (fileName == null || existingFileNames.contains(fileName)) {
                continue;
            }
            String text;
            try (InputStream in = res.getInputStream()) {
                text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            } catch (Exception e) {
                log.warn("读取预置资料 {} 失败：{}", fileName, e.getMessage());
                continue;
            }
            docService.importPreset(stripExtension(fileName), fileName, text);
            imported++;
        }
        if (imported > 0) {
            log.info("已导入 {} 份系统预置课程资料", imported);
        }
    }

    private String stripExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }
}
