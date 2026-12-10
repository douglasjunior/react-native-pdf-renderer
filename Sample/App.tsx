import { RefObject, useCallback, useEffect, useRef, useState } from 'react';
import {
  Alert,
  Button,
  Linking,
  Modal,
  StatusBar,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import { SafeAreaProvider, SafeAreaView } from 'react-native-safe-area-context';
import PdfRendererView, {
  PdfRendererViewRefType,
  PdfRendererViewSearchError,
  PdfRendererViewSearchMatch,
} from 'react-native-pdf-renderer';
import { File, Paths } from 'expo-file-system';
// import ReactNativeBlobUtil from 'react-native-blob-util';

const PDF_URL =
  'https://github.com/douglasjunior/react-native-pdf-renderer/raw/refs/heads/main/Sample/A17_FlightPlan.pdf'; // 618 pages
// const PDF_URL = 'https://github.com/ArturT/Test-PDF-Files/raw/refs/heads/master/not_encrypted.pdf'; // 1 pages
// const PDF_URL = 'https://github.com/ArturT/Test-PDF-Files/raw/refs/heads/master/corrupted.pdf'; // corrupted

const styles = StyleSheet.create({
  container: {
    flex: 1,
  },
  pdfWrapper: {
    flex: 1,
  },
  pageButtons: {
    flexDirection: 'row',
    gap: 1,
    marginTop: 8,
  },
  pageButton: {
    flex: 1,
  },
  searchBar: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
    paddingHorizontal: 8,
    marginTop: 8,
  },
  searchInput: {
    flex: 1,
    borderWidth: StyleSheet.hairlineWidth,
    borderRadius: 4,
    paddingHorizontal: 8,
    paddingVertical: 4,
  },
  pdf: {
    margin: 24,
    backgroundColor: 'transparent',
  },
  pageIndicatorContainer: {
    position: 'absolute',
    bottom: 16,
    left: 0,
    right: 0,
    alignItems: 'center',
  },
  pageIndicatorText: {
    backgroundColor: 'rgba(255,255,255,0.5)',
    color: 'black',
    padding: 4,
    borderRadius: 4,
  },
});

type SearchBarProps = {
  pdfRef: RefObject<PdfRendererViewRefType | null>;
};

const SearchBar = ({ pdfRef }: SearchBarProps) => {
  const [query, setQuery] = useState('');
  const [matches, setMatches] = useState<PdfRendererViewSearchMatch[]>([]);
  const [focused, setFocused] = useState(-1);

  const search = async () => {
    try {
      const found = (await pdfRef.current?.search(query)) ?? [];
      setMatches(found);
      setFocused(-1);
    } catch (error) {
      if (
        error instanceof PdfRendererViewSearchError &&
        error.reason === 'cancelled'
      ) {
        return;
      }
      Alert.alert('Search', String(error));
    }
  };

  const focus = (step: number) => {
    if (matches.length === 0) {
      return;
    }
    const next = (focused + step + matches.length) % matches.length;
    setFocused(next);
    pdfRef.current?.focusSearchMatch(next);
  };

  const clear = () => {
    pdfRef.current?.clearSearch();
    setMatches([]);
    setFocused(-1);
  };

  return (
    <View style={styles.searchBar}>
      <TextInput
        style={styles.searchInput}
        placeholder="Search"
        value={query}
        onChangeText={setQuery}
        onSubmitEditing={search}
        returnKeyType="search"
        autoCapitalize="none"
        autoCorrect={false}
      />
      <Text>
        {matches.length > 0 ? `${focused + 1}/${matches.length}` : ''}
      </Text>
      <Button title="<" onPress={() => focus(-1)} />
      <Button title=">" onPress={() => focus(1)} />
      <Button title="Clear" onPress={clear} />
    </View>
  );
};

const PdfView = ({ source }: { source: string }) => {
  const [totalPages, setTotalPages] = useState(0);
  const [currentPage, setCurrentPage] = useState(0);
  const [singlePage, setSinglePage] = useState(false);
  const [scale, setScale] = useState(1);
  const pdfRef = useRef<PdfRendererViewRefType>(null);

  const dim = Math.min((scale - 1) / 2, 1);

  return (
    <View style={styles.pdfWrapper}>
      <Button
        title="Single Page"
        onPress={() => setSinglePage(prev => !prev)}
      />
      <View style={styles.pageButtons}>
        <View style={styles.pageButton}>
          <Button
            title="First"
            onPress={() => pdfRef.current?.scrollToIndex(0)}
          />
        </View>
        <View style={styles.pageButton}>
          <Button
            title="Page 10"
            onPress={() => pdfRef.current?.scrollToIndex(9)}
          />
        </View>
        <View style={styles.pageButton}>
          <Button
            title="Last"
            onPress={() => pdfRef.current?.scrollToIndex(totalPages - 1)}
          />
        </View>
      </View>
      <SearchBar pdfRef={pdfRef} />
      <View
        style={[
          styles.pdfWrapper,
          { backgroundColor: `rgba(0, 0, 0, ${0.85 * dim})` },
        ]}>
        <PdfRendererView
          ref={pdfRef}
          style={styles.pdf}
          source={source}
          distanceBetweenPages={16}
          maxZoom={20}
          maxPageResolution={2048}
          singlePage={singlePage}
          onPageChange={(current, total) => {
            console.log('onPageChange', { current, total });
            setCurrentPage(current);
            setTotalPages(total);
          }}
          onScaleChange={newScale => {
            console.log('onScaleChange', { scale: newScale });
            setScale(newScale);
          }}
          onError={({ reason }) => {
            console.warn('Error loading PDF', { reason });
            Alert.alert('Error', `Error loading PDF (${reason})`);
          }}
          onLinkPress={({ url }) => {
            console.log('onLinkPress', { url });
            Alert.alert('Open link?', url, [
              { text: 'Cancel', style: 'cancel' },
              { text: 'Open', onPress: () => Linking.openURL(url) },
            ]);
          }}
        />
        <View style={styles.pageIndicatorContainer}>
          <Text style={styles.pageIndicatorText}>
            {currentPage + 1}/{totalPages} · {scale.toFixed(1)}x
          </Text>
        </View>
      </View>
    </View>
  );
};

function App() {
  return (
    <SafeAreaProvider>
      <StatusBar barStyle="dark-content" />
      <AppContent />
    </SafeAreaProvider>
  );
}

function AppContent() {
  const [downloading, setDownloading] = useState(false);

  const [toggle, setToggle] = useState(true);
  const [modalVisible, setModalVisible] = useState(false);
  const [source, setSource] = useState<string>();

  const downloadWithExpoFileSystem = useCallback(async () => {
    try {
      setDownloading(true);
      /**
       * Download the PDF file with any other library, like "expo-file-system", "rn-fetch-blob" or "react-native-blob-util"
       */
      const downloadedFile = await File.downloadFileAsync(
        PDF_URL,
        Paths.document,
        { idempotent: true },
      );
      /*
       * Then, set the local file URI to state and pass to the PdfRendererView source prop.
       */
      setSource(downloadedFile.uri);
    } catch (err) {
      console.warn(err);
    } finally {
      setDownloading(false);
    }
  }, []);

  // const downloadWithBlobUtil = useCallback(async () => {
  //   try {
  //     setDownloading(true);
  //     /**
  //      * Download the PDF file with any other library, like "expo-file-system", "rn-fetch-blob" or "react-native-blob-util"
  //      */
  //     const dirs = ReactNativeBlobUtil.fs.dirs;
  //     const response = await ReactNativeBlobUtil.config({
  //       path: dirs.DocumentDir + '/file.pdf',
  //     }).fetch('GET', PDF_URL);
  //     /*
  //      * Then, set the local file URI to state and pass to the PdfRendererView source prop.
  //      */
  //     setSource(response.path());
  //   } catch (err) {
  //     console.warn(err);
  //   } finally {
  //     setDownloading(false);
  //   }
  // }, []);

  useEffect(() => {
    downloadWithExpoFileSystem();
    // downloadWithBlobUtil();
  }, [downloadWithExpoFileSystem]);

  const renderPdfView = () => {
    if (downloading || !source) {
      return <Text>Downloading...</Text>;
    }

    return <PdfView source={source} />;
  };

  return (
    <SafeAreaView style={styles.container}>
      <Button title="Mount/Unmount" onPress={() => setToggle(prev => !prev)} />
      <Button title="Show modal" onPress={() => setModalVisible(true)} />

      {toggle ? renderPdfView() : <Text>Unmounted</Text>}

      <Modal
        visible={modalVisible}
        onRequestClose={() => setModalVisible(false)}
        navigationBarTranslucent={false}
        statusBarTranslucent={false}>
        <SafeAreaView style={styles.container}>
          <Button title="Close modal" onPress={() => setModalVisible(false)} />
          {renderPdfView()}
        </SafeAreaView>
      </Modal>
    </SafeAreaView>
  );
}

export default App;
